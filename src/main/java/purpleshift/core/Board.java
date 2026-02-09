package purpleshift.core;

import java.util.*;

public class Board {

    private final int rows;
    private final int cols;
    private final TileType[][] grid;
    private final Random random = new Random();

    private int movesLeft = 20;
    private int score = 0;

    // MEGA pending (color-bomb)
    private boolean megaPending = false;
    private TileType megaTargetType = null;

    public Board(int rows, int cols) {
        this.rows = rows;
        this.cols = cols;
        this.grid = new TileType[rows][cols];
        generateBoard();
    }

    // -------------------- BASIC TYPES --------------------

    private TileType[] basicTypes() {
        return new TileType[] {
                TileType.GOFRA,
                TileType.PURPLE_BOX,
                TileType.BARCODE,
                TileType.ROHLYA,
                TileType.VEST,
                TileType.FORM
        };
    }

    private boolean isSpecial(TileType t) {
        return t == TileType.LINE_HORIZONTAL ||
                t == TileType.LINE_VERTICAL ||
                t == TileType.BOMB ||
                t == TileType.MEGA_CORE;
    }

    private boolean inBounds(int r, int c) {
        return r >= 0 && r < rows && c >= 0 && c < cols;
    }

    public TileType get(int r, int c) { return grid[r][c]; }

    public void setMoves(int moves) { this.movesLeft = moves; }
    public int getMovesLeft() { return movesLeft; }
    public int getScore() { return score; }

    // -------------------- INIT --------------------

    private void generateBoard() {
        TileType[] basics = basicTypes();

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                TileType t;
                do {
                    t = basics[random.nextInt(basics.length)];
                    grid[r][c] = t;
                } while (createsMatch(r, c));
            }
        }

        if (!hasPossibleMoves()) shuffleUntilPlayable();
    }

    private boolean createsMatch(int row, int col) {
        TileType current = grid[row][col];
        if (current == null) return false;

        if (col >= 2 && grid[row][col-1] == current && grid[row][col-2] == current) return true;
        if (row >= 2 && grid[row-1][col] == current && grid[row-2][col] == current) return true;

        return false;
    }

    private void swapCells(int r1, int c1, int r2, int c2) {
        TileType tmp = grid[r1][c1];
        grid[r1][c1] = grid[r2][c2];
        grid[r2][c2] = tmp;
    }

    public boolean areAdjacent(int r1, int c1, int r2, int c2) {
        return (Math.abs(r1 - r2) + Math.abs(c1 - c2)) == 1;
    }

    // -------------------- SPECIAL + SPECIAL COMBO --------------------
    // эффект делаем через megaPending/remove в findMatches (чтобы UI анимировал единообразно)

    private boolean handleSpecialSpecialSwap(TileType a, TileType b, int r1, int c1, int r2, int c2) {
        if (!isSpecial(a) || !isSpecial(b)) return false;

        // MEGA + что угодно: просто ставим pending и цель
        if (a == TileType.MEGA_CORE || b == TileType.MEGA_CORE) {
            TileType target = (a == TileType.MEGA_CORE) ? b : a;

            // MEGA + MEGA = wipe all
            megaPending = true;
            megaTargetType = (a == TileType.MEGA_CORE && b == TileType.MEGA_CORE) ? null : target;
            return true;
        }

        // LINE + LINE => wipe row + col (крест)
        // BOMB + BOMB => 5x5
        // LINE + BOMB => 3 линии (row-1,row,row+1) или (col-1,col,col+1) по направлению линии
        // Реализуем через "виртуальный pending" с пометкой: проще — сразу занулим клетки и вернём true,
        // а UI увидит матч через findMatches()? Нет. Поэтому делаем megaPending как триггер "wipe pattern".
        // Чтобы не плодить новые pending-типы, сделаем: сразу создаём remove в findMatches через новый флаг.
        // (минимально: используем comboPendingRemoveSet)

        Set<Position> comboRemove = new HashSet<>();
        int rr = r2, cc = c2; // центр эффекта на второй клетке (куда "свапнули")

        if ((a == TileType.LINE_HORIZONTAL && b == TileType.LINE_VERTICAL) ||
                (a == TileType.LINE_VERTICAL && b == TileType.LINE_HORIZONTAL)) {

            for (int r = 0; r < rows; r++) if (grid[r][cc] != null) comboRemove.add(new Position(r, cc));
            for (int c = 0; c < cols; c++) if (grid[rr][c] != null) comboRemove.add(new Position(rr, c));
            pendingRemove = comboRemove;
            return true;
        }

        if (a == TileType.BOMB && b == TileType.BOMB) {
            for (int r = rr - 2; r <= rr + 2; r++)
                for (int c = cc - 2; c <= cc + 2; c++)
                    if (inBounds(r,c) && grid[r][c] != null) comboRemove.add(new Position(r,c));
            pendingRemove = comboRemove;
            return true;
        }

        if ((a == TileType.LINE_HORIZONTAL && b == TileType.BOMB) ||
                (a == TileType.BOMB && b == TileType.LINE_HORIZONTAL)) {

            for (int r = rr - 1; r <= rr + 1; r++) {
                if (!inBounds(r,0)) continue;
                for (int c = 0; c < cols; c++) if (grid[r][c] != null) comboRemove.add(new Position(r,c));
            }
            pendingRemove = comboRemove;
            return true;
        }

        if ((a == TileType.LINE_VERTICAL && b == TileType.BOMB) ||
                (a == TileType.BOMB && b == TileType.LINE_VERTICAL)) {

            for (int c = cc - 1; c <= cc + 1; c++) {
                if (!inBounds(0,c)) continue;
                for (int r = 0; r < rows; r++) if (grid[r][c] != null) comboRemove.add(new Position(r,c));
            }
            pendingRemove = comboRemove;
            return true;
        }

        // прочие пары — пока не комбинируем
        return false;
    }

    // pending remove для спец-комбо (не MEGA)
    private Set<Position> pendingRemove = null;

    // -------------------- SWAP --------------------

    public boolean swap(int r1, int c1, int r2, int c2) {
        if (movesLeft <= 0) return false;
        if (!inBounds(r1, c1) || !inBounds(r2, c2)) return false;
        if (!areAdjacent(r1, c1, r2, c2)) return false;

        TileType a = grid[r1][c1];
        TileType b = grid[r2][c2];
        if (a == null || b == null) return false;

        // делаем swap
        swapCells(r1, c1, r2, c2);

        // спец+спец?
        if (handleSpecialSpecialSwap(a, b, r1, c1, r2, c2)) {
            movesLeft--;
            return true;
        }

        // MEGA + anything обычный (если один из тайлов MEGA)
        if (a == TileType.MEGA_CORE || b == TileType.MEGA_CORE) {
            movesLeft--;
            TileType target = (a == TileType.MEGA_CORE) ? b : a;
            megaPending = true;
            megaTargetType = target;
            return true;
        }

        // обычный swap валиден только если создаёт матч/спец
        MatchResult mr = findMatches();
        if (!mr.remove().isEmpty() || !mr.specialSpawns().isEmpty()) {
            movesLeft--;
            return true;
        }

        // rollback
        swapCells(r1, c1, r2, c2);
        return false;
    }

    // -------------------- MATCH RESULT --------------------

    public record MatchResult(Set<Position> remove,
                              Map<Position, TileType> specialSpawns) {}

    public MatchResult findMatches() {

        // 0) pendingRemove from спец-комбо
        if (pendingRemove != null) {
            Set<Position> r = pendingRemove;
            pendingRemove = null;
            return new MatchResult(r, new HashMap<>());
        }

        // 1) MEGA pending
        if (megaPending) {
            megaPending = false;

            Set<Position> remove = new HashSet<>();
            Map<Position, TileType> specials = new HashMap<>();

            if (megaTargetType == null) {
                for (int r = 0; r < rows; r++)
                    for (int c = 0; c < cols; c++)
                        if (grid[r][c] != null) remove.add(new Position(r, c));
            } else {
                for (int r = 0; r < rows; r++)
                    for (int c = 0; c < cols; c++)
                        if (grid[r][c] == megaTargetType) remove.add(new Position(r, c));

                for (int r = 0; r < rows; r++)
                    for (int c = 0; c < cols; c++)
                        if (grid[r][c] == TileType.MEGA_CORE) remove.add(new Position(r, c));
            }

            return new MatchResult(remove, specials);
        }

        Set<Position> remove = new HashSet<>();
        Map<Position, TileType> specials = new HashMap<>();

        boolean[][] hHit = new boolean[rows][cols];
        boolean[][] vHit = new boolean[rows][cols];

        // горизонты
        for (int r = 0; r < rows; r++) {
            int streak = 1;
            for (int c = 1; c < cols; c++) {
                TileType cur = grid[r][c];
                TileType prev = grid[r][c - 1];

                if (cur != null && cur == prev) streak++;
                else {
                    if (streak >= 3 && prev != null) {
                        for (int k = 0; k < streak; k++) hHit[r][c - 1 - k] = true;
                    }
                    streak = 1;
                }
            }
            TileType last = grid[r][cols - 1];
            if (streak >= 3 && last != null) {
                for (int k = 0; k < streak; k++) hHit[r][cols - 1 - k] = true;
            }
        }

        // вертикали
        for (int c = 0; c < cols; c++) {
            int streak = 1;
            for (int r = 1; r < rows; r++) {
                TileType cur = grid[r][c];
                TileType prev = grid[r - 1][c];

                if (cur != null && cur == prev) streak++;
                else {
                    if (streak >= 3 && prev != null) {
                        for (int k = 0; k < streak; k++) vHit[r - 1 - k][c] = true;
                    }
                    streak = 1;
                }
            }
            TileType last = grid[rows - 1][c];
            if (streak >= 3 && last != null) {
                for (int k = 0; k < streak; k++) vHit[rows - 1 - k][c] = true;
            }
        }

        // пересечения -> BOMB
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (hHit[r][c] && vHit[r][c] && grid[r][c] != null) {
                    specials.put(new Position(r, c), TileType.BOMB);
                }
            }
        }

        // remove из hit, кроме позиций спец-спавнов
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if ((hHit[r][c] || vHit[r][c]) && grid[r][c] != null) {
                    Position p = new Position(r, c);
                    if (!specials.containsKey(p)) remove.add(p);
                }
            }
        }

        applyLineSpecials(remove, specials);
        return new MatchResult(remove, specials);
    }

    private void applyLineSpecials(Set<Position> remove, Map<Position, TileType> specials) {
        // horizontal 4/5
        for (int r = 0; r < rows; r++) {
            int streak = 1;
            for (int c = 1; c < cols; c++) {
                TileType cur = grid[r][c];
                TileType prev = grid[r][c - 1];

                if (cur != null && cur == prev) streak++;
                else {
                    if (streak >= 4 && prev != null) {
                        int start = c - streak;
                        spawnLineSpecial(r, start, streak, true, remove, specials);
                    }
                    streak = 1;
                }
            }
            TileType last = grid[r][cols - 1];
            if (streak >= 4 && last != null) {
                int start = cols - streak;
                spawnLineSpecial(r, start, streak, true, remove, specials);
            }
        }

        // vertical 4/5
        for (int c = 0; c < cols; c++) {
            int streak = 1;
            for (int r = 1; r < rows; r++) {
                TileType cur = grid[r][c];
                TileType prev = grid[r - 1][c];

                if (cur != null && cur == prev) streak++;
                else {
                    if (streak >= 4 && prev != null) {
                        int start = r - streak;
                        spawnLineSpecial(start, c, streak, false, remove, specials);
                    }
                    streak = 1;
                }
            }
            TileType last = grid[rows - 1][c];
            if (streak >= 4 && last != null) {
                int start = rows - streak;
                spawnLineSpecial(start, c, streak, false, remove, specials);
            }
        }
    }

    private void spawnLineSpecial(int startRow, int startCol,
                                  int length, boolean horizontal,
                                  Set<Position> remove,
                                  Map<Position, TileType> specials) {

        int midIndex = (length >= 5) ? (length / 2) : 1;
        int sr = horizontal ? startRow : startRow + midIndex;
        int sc = horizontal ? startCol + midIndex : startCol;
        Position specialPos = new Position(sr, sc);

        if (specials.containsKey(specialPos) && specials.get(specialPos) == TileType.BOMB) {
            for (int i = 0; i < length; i++) {
                int r = horizontal ? startRow : startRow + i;
                int c = horizontal ? startCol + i : startCol;
                Position p = new Position(r, c);
                if (!p.equals(specialPos)) remove.add(p);
            }
            return;
        }

        TileType specialType = (length >= 5) ? TileType.MEGA_CORE :
                (horizontal ? TileType.LINE_HORIZONTAL : TileType.LINE_VERTICAL);

        specials.put(specialPos, specialType);

        for (int i = 0; i < length; i++) {
            int r = horizontal ? startRow : startRow + i;
            int c = horizontal ? startCol + i : startCol;
            Position p = new Position(r, c);
            if (!p.equals(specialPos)) remove.add(p);
        }
        remove.remove(specialPos);
    }

    // -------------------- APPLY MATCH (returns info for missions & VFX) --------------------

    public record ApplyInfo(
            Map<TileType, Integer> removedCount,
            List<TileType> specialsCreated,
            boolean megaLikeBigWipe
    ) {}

    public ApplyInfo applyMatchResult(MatchResult result, double multiplier) {

        // 1) стартовый набор на удаление
        Set<Position> toRemove = new HashSet<>(result.remove());

        // 2) рекурсивная активация спец-тайлов (фикс цепочек)
        Queue<Position> q = new ArrayDeque<>(toRemove);
        Set<Position> processed = new HashSet<>();

        while (!q.isEmpty()) {
            Position p = q.poll();
            if (!processed.add(p)) continue;

            TileType t = grid[p.row()][p.col()];
            int before = toRemove.size();
            expandBySpecial(t, p, toRemove);

            if (toRemove.size() > before) {
                for (Position np : toRemove) if (!processed.contains(np)) q.add(np);
            }
        }

        // 3) считаем removedCount ДО null
        Map<TileType, Integer> removedCount = new EnumMap<>(TileType.class);
        boolean megaWipe = false;

        for (Position p : toRemove) {
            TileType t = grid[p.row()][p.col()];
            if (t != null) {
                removedCount.put(t, removedCount.getOrDefault(t, 0) + 1);
                if (t == TileType.MEGA_CORE) megaWipe = true;
            }
        }

        // 4) удаляем
        for (Position p : toRemove) grid[p.row()][p.col()] = null;

        // 5) ставим спец-спавны
        List<TileType> specialsCreated = new ArrayList<>();
        for (Map.Entry<Position, TileType> e : result.specialSpawns().entrySet()) {
            Position p = e.getKey();
            TileType st = e.getValue();
            grid[p.row()][p.col()] = st;
            specialsCreated.add(st);
        }

        // 6) score
        score += (int) (toRemove.size() * 10 * multiplier);

        return new ApplyInfo(removedCount, specialsCreated, megaWipe);
    }

    private void expandBySpecial(TileType t, Position origin, Set<Position> toRemove) {
        if (t == null) return;

        int r = origin.row();
        int c = origin.col();

        if (t == TileType.LINE_HORIZONTAL) {
            for (int cc = 0; cc < cols; cc++) if (grid[r][cc] != null) toRemove.add(new Position(r, cc));
        } else if (t == TileType.LINE_VERTICAL) {
            for (int rr = 0; rr < rows; rr++) if (grid[rr][c] != null) toRemove.add(new Position(rr, c));
        } else if (t == TileType.BOMB) {
            for (int rr = r - 1; rr <= r + 1; rr++)
                for (int cc = c - 1; cc <= c + 1; cc++)
                    if (inBounds(rr, cc) && grid[rr][cc] != null) toRemove.add(new Position(rr, cc));
        } else if (t == TileType.MEGA_CORE) {
            for (int rr = 0; rr < rows; rr++)
                for (int cc = 0; cc < cols; cc++)
                    if (grid[rr][cc] != null) toRemove.add(new Position(rr, cc));
        }
    }

    // -------------------- FALL --------------------

    public record FallMove(int fromRow, int col, int toRow, TileType type) {}
    public record Spawn(int row, int col, TileType type) {}
    public record FallStep(List<FallMove> moves, List<Spawn> spawns) {}

    public FallStep settle() {
        List<FallMove> moves = new ArrayList<>();
        List<Spawn> spawns = new ArrayList<>();
        TileType[] basics = basicTypes();

        for (int c = 0; c < cols; c++) {
            List<TileType> kept = new ArrayList<>();
            List<Integer> fromRows = new ArrayList<>();

            for (int r = rows - 1; r >= 0; r--) {
                if (grid[r][c] != null) {
                    kept.add(grid[r][c]);
                    fromRows.add(r);
                }
            }

            int write = rows - 1;

            for (int i = 0; i < kept.size(); i++) {
                TileType t = kept.get(i);
                int from = fromRows.get(i);
                if (from != write) moves.add(new FallMove(from, c, write, t));
                grid[write][c] = t;
                write--;
            }

            for (int r = write; r >= 0; r--) {
                TileType t = basics[random.nextInt(basics.length)];
                grid[r][c] = t;
                spawns.add(new Spawn(r, c, t));
            }
        }

        return new FallStep(moves, spawns);
    }

    // -------------------- MOVES / SHUFFLE --------------------

    public void shuffleUntilPlayable() {
        TileType[] basics = basicTypes();
        int guard = 0;
        do {
            guard++;
            for (int r = 0; r < rows; r++)
                for (int c = 0; c < cols; c++)
                    grid[r][c] = basics[random.nextInt(basics.length)];
        } while ((!findMatches().remove().isEmpty() || !hasPossibleMoves()) && guard < 500);
    }

    public boolean hasPossibleMoves() {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (c + 1 < cols && testSwapForMatch(r, c, r, c + 1)) return true;
                if (r + 1 < rows && testSwapForMatch(r, c, r + 1, c)) return true;
                if (grid[r][c] == TileType.MEGA_CORE) return true;
            }
        }
        return false;
    }

    private boolean testSwapForMatch(int r1, int c1, int r2, int c2) {
        swapCells(r1, c1, r2, c2);
        MatchResult mr = findMatches();
        boolean ok = !mr.remove().isEmpty() || !mr.specialSpawns().isEmpty();
        swapCells(r1, c1, r2, c2);
        return ok;
    }

    // -------------------- PERK HELPERS --------------------

    public void placeRandomSpecial(TileType type) {
        List<Position> cells = new ArrayList<>();
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++)
                if (grid[r][c] != null) cells.add(new Position(r,c));

        if (cells.isEmpty()) return;
        Position p = cells.get(random.nextInt(cells.size()));
        grid[p.row()][p.col()] = type;
    }
}
