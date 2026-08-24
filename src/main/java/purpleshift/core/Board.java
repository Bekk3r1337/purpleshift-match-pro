package purpleshift.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Random;
import java.util.Set;

public final class Board {
    private static final TileType[] BASIC_TYPES = {
            TileType.GOFRA, TileType.PURPLE_BOX, TileType.BARCODE,
            TileType.ROHLYA, TileType.VEST, TileType.FORM
    };

    private final int rows;
    private final int cols;
    private final TileType[][] grid;
    private final ObstacleType[][] obstacles;
    private final int[][] obstacleHealth;
    private final Random random;

    private int movesLeft = 20;
    private int score;
    private int turnsPlayed;
    private int modifierAppliedTurn = -1;
    private Position lastSwapStart;
    private Position lastSwapTarget;
    private Set<Position> pendingRemove;
    private LevelModifier modifier = LevelModifier.NONE;

    public Board(int rows, int cols) { this(rows, cols, new Random()); }
    public Board(int rows, int cols, long seed) { this(rows, cols, new Random(seed)); }

    Board(int rows, int cols, Random random) {
        if (rows < 3 || cols < 3) throw new IllegalArgumentException("Board must be at least 3x3");
        this.rows = rows;
        this.cols = cols;
        this.random = random;
        this.grid = new TileType[rows][cols];
        this.obstacles = new ObstacleType[rows][cols];
        this.obstacleHealth = new int[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) obstacles[r][c] = ObstacleType.NONE;
        }
        generateBoard();
    }

    public int rows() { return rows; }
    public int cols() { return cols; }
    public TileType get(int row, int col) { return grid[row][col]; }
    public ObstacleType getObstacle(int row, int col) { return obstacles[row][col]; }
    public int getObstacleHealth(int row, int col) { return obstacleHealth[row][col]; }
    public int getMovesLeft() { return movesLeft; }
    public int getScore() { return score; }
    public int getTurnsPlayed() { return turnsPlayed; }
    public void setMoves(int moves) { movesLeft = Math.max(0, moves); }
    public void addMoves(int moves) { movesLeft = Math.max(0, movesLeft + moves); }

    public void configure(LevelDefinition definition) {
        modifier = definition.modifier();
        List<Position> cells = allCells();
        Collections.shuffle(cells, random);

        int cursor = 0;
        for (ObstaclePlan plan : definition.obstacles()) {
            if (plan.type().isConveyor()) {
                placeConveyor(plan.type(), plan.count());
                continue;
            }
            int placed = 0;
            while (placed < plan.count() && cursor < cells.size()) {
                Position p = cells.get(cursor++);
                if (obstacles[p.row()][p.col()] != ObstacleType.NONE) continue;
                setObstacle(p.row(), p.col(), plan.type(), plan.health());
                placed++;
            }
        }

        List<Position> deliveryCells = new ArrayList<>();
        for (int r = 0; r < Math.min(3, rows); r++) {
            for (int c = 0; c < cols; c++) {
                if (!obstacles[r][c].blocksGravity() && obstacles[r][c] != ObstacleType.LOCK) {
                    deliveryCells.add(new Position(r, c));
                }
            }
        }
        Collections.shuffle(deliveryCells, random);
        for (int i = 0; i < Math.min(definition.deliveryCrates(), deliveryCells.size()); i++) {
            Position p = deliveryCells.get(i);
            grid[p.row()][p.col()] = TileType.DELIVERY_CRATE;
        }
        if (!hasPossibleMoves()) shuffleUntilPlayable();
    }

    private void placeConveyor(ObstacleType type, int count) {
        int remaining = count;
        int startRow = random.nextInt(rows);
        for (int offset = 0; offset < rows && remaining > 0; offset++) {
            int row = (startRow + offset) % rows;
            for (int c = 0; c < cols && remaining > 0; c++) {
                if (obstacles[row][c] == ObstacleType.NONE) {
                    obstacles[row][c] = type;
                    obstacleHealth[row][c] = 1;
                    remaining--;
                }
            }
        }
    }

    private void setObstacle(int row, int col, ObstacleType type, int health) {
        obstacles[row][col] = type;
        obstacleHealth[row][col] = Math.max(1, health);
        if (type.blocksGravity()) grid[row][col] = null;
    }

    private void generateBoard() {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                do {
                    grid[r][c] = randomBasic();
                } while (createsInitialMatch(r, c));
            }
        }
        if (!hasPossibleMoves()) shuffleUntilPlayable();
    }

    private TileType randomBasic() { return BASIC_TYPES[random.nextInt(BASIC_TYPES.length)]; }

    private boolean createsInitialMatch(int row, int col) {
        TileType current = grid[row][col];
        if (col >= 2 && grid[row][col - 1] == current && grid[row][col - 2] == current) return true;
        return row >= 2 && grid[row - 1][col] == current && grid[row - 2][col] == current;
    }

    public boolean areAdjacent(int r1, int c1, int r2, int c2) {
        return Math.abs(r1 - r2) + Math.abs(c1 - c2) == 1;
    }

    public boolean swap(int r1, int c1, int r2, int c2) {
        if (movesLeft <= 0 || !inBounds(r1, c1) || !inBounds(r2, c2)) return false;
        if (!areAdjacent(r1, c1, r2, c2) || !isMovable(r1, c1) || !isMovable(r2, c2)) return false;

        TileType first = grid[r1][c1];
        TileType second = grid[r2][c2];
        Position firstPosition = new Position(r1, c1);
        Position secondPosition = new Position(r2, c2);
        swapCells(firstPosition, secondPosition);
        lastSwapStart = firstPosition;
        lastSwapTarget = secondPosition;

        boolean accepted = false;
        if (first.isSpecial() && second.isSpecial()) {
            pendingRemove = specialCombo(first, second, secondPosition, firstPosition);
            accepted = true;
        } else if (first == TileType.MEGA_CORE || second == TileType.MEGA_CORE) {
            TileType target = first == TileType.MEGA_CORE ? second : first;
            if (target.isMatchable()) {
                pendingRemove = new LinkedHashSet<>();
                forEachCell((r, c) -> {
                    if (grid[r][c] == target || grid[r][c] == TileType.MEGA_CORE) {
                        pendingRemove.add(new Position(r, c));
                    }
                });
                accepted = true;
            }
        } else {
            MatchResult result = detectMatches();
            accepted = !result.remove().isEmpty() || !result.specialSpawns().isEmpty();
        }

        if (!accepted) {
            swapCells(firstPosition, secondPosition);
            lastSwapStart = null;
            lastSwapTarget = null;
            return false;
        }

        movesLeft--;
        turnsPlayed++;
        return true;
    }

    private boolean isMovable(int row, int col) {
        return grid[row][col] != null && !obstacles[row][col].blocksSwap();
    }

    private Set<Position> specialCombo(TileType first, TileType second, Position firstNow, Position secondNow) {
        Set<Position> remove = new LinkedHashSet<>();
        if (first == TileType.MEGA_CORE && second == TileType.MEGA_CORE) {
            forEachCell((r, c) -> { if (grid[r][c] != null) remove.add(new Position(r, c)); });
            return remove;
        }

        if (first == TileType.MEGA_CORE || second == TileType.MEGA_CORE) {
            TileType special = first == TileType.MEGA_CORE ? second : first;
            Position megaPosition = first == TileType.MEGA_CORE ? firstNow : secondNow;
            Position specialPosition = first == TileType.MEGA_CORE ? secondNow : firstNow;
            remove.add(megaPosition);
            remove.add(specialPosition);
            TileType target = mostFrequentBasic();
            forEachCell((r, c) -> {
                if (grid[r][c] == target) addVirtualSpecialEffect(special, new Position(r, c), remove);
            });
            return remove;
        }

        boolean firstLine = isLine(first);
        boolean secondLine = isLine(second);
        if (firstLine && secondLine) {
            addRow(firstNow.row(), remove);
            addColumn(firstNow.col(), remove);
            addRow(secondNow.row(), remove);
            addColumn(secondNow.col(), remove);
            return remove;
        }
        if (first == TileType.BOMB && second == TileType.BOMB) {
            addRadius(firstNow, 2, remove);
            addRadius(secondNow, 2, remove);
            return remove;
        }
        if ((firstLine && second == TileType.BOMB) || (secondLine && first == TileType.BOMB)) {
            TileType line = firstLine ? first : second;
            Position center = firstLine ? firstNow : secondNow;
            if (line == TileType.LINE_HORIZONTAL) {
                for (int r = center.row() - 1; r <= center.row() + 1; r++) addRow(r, remove);
            } else {
                for (int c = center.col() - 1; c <= center.col() + 1; c++) addColumn(c, remove);
            }
            return remove;
        }
        addVirtualSpecialEffect(first, firstNow, remove);
        addVirtualSpecialEffect(second, secondNow, remove);
        return remove;
    }

    private TileType mostFrequentBasic() {
        Map<TileType, Integer> counts = new EnumMap<>(TileType.class);
        forEachCell((r, c) -> {
            TileType type = grid[r][c];
            if (type != null && type.isMatchable()) counts.merge(type, 1, Integer::sum);
        });
        return counts.entrySet().stream().max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey).orElse(TileType.PURPLE_BOX);
    }

    private static boolean isLine(TileType type) {
        return type == TileType.LINE_HORIZONTAL || type == TileType.LINE_VERTICAL;
    }

    public record MatchResult(Set<Position> remove, Map<Position, TileType> specialSpawns) {
        public MatchResult {
            remove = Set.copyOf(remove);
            specialSpawns = Map.copyOf(specialSpawns);
        }
    }

    private record Run(boolean horizontal, int fixed, int start, int length, TileType type) {
        boolean contains(Position p) {
            return horizontal
                    ? p.row() == fixed && p.col() >= start && p.col() < start + length
                    : p.col() == fixed && p.row() >= start && p.row() < start + length;
        }
        Position middle() {
            int offset = length / 2;
            return horizontal ? new Position(fixed, start + offset) : new Position(start + offset, fixed);
        }
    }

    public MatchResult findMatches() {
        if (pendingRemove != null) {
            Set<Position> result = pendingRemove;
            pendingRemove = null;
            return new MatchResult(result, Map.of());
        }
        return detectMatches();
    }

    private MatchResult detectMatches() {
        List<Run> runs = findRuns();
        if (runs.isEmpty()) return new MatchResult(Set.of(), Map.of());

        boolean[][] horizontal = new boolean[rows][cols];
        boolean[][] vertical = new boolean[rows][cols];
        for (Run run : runs) {
            for (int i = 0; i < run.length(); i++) {
                int r = run.horizontal() ? run.fixed() : run.start() + i;
                int c = run.horizontal() ? run.start() + i : run.fixed();
                if (run.horizontal()) horizontal[r][c] = true;
                else vertical[r][c] = true;
            }
        }

        Map<Position, TileType> spawns = new HashMap<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (horizontal[r][c] && vertical[r][c]) {
                    spawns.put(new Position(r, c), TileType.BOMB);
                }
            }
        }

        for (Run run : runs) {
            if (run.length() < 4) continue;
            Position spawn = preferredSpawn(run);
            TileType type = run.length() >= 5
                    ? TileType.MEGA_CORE
                    : run.horizontal() ? TileType.LINE_HORIZONTAL : TileType.LINE_VERTICAL;
            spawns.merge(spawn, type, Board::strongerSpecial);
        }

        Set<Position> remove = new LinkedHashSet<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Position p = new Position(r, c);
                if ((horizontal[r][c] || vertical[r][c]) && !spawns.containsKey(p)) remove.add(p);
            }
        }
        return new MatchResult(remove, spawns);
    }

    private List<Run> findRuns() {
        List<Run> runs = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            int start = 0;
            while (start < cols) {
                TileType type = grid[r][start];
                int end = start + 1;
                while (end < cols && type != null && type.isMatchable() && grid[r][end] == type) end++;
                if (type != null && type.isMatchable() && end - start >= 3) runs.add(new Run(true, r, start, end - start, type));
                start = Math.max(end, start + 1);
            }
        }
        for (int c = 0; c < cols; c++) {
            int start = 0;
            while (start < rows) {
                TileType type = grid[start][c];
                int end = start + 1;
                while (end < rows && type != null && type.isMatchable() && grid[end][c] == type) end++;
                if (type != null && type.isMatchable() && end - start >= 3) runs.add(new Run(false, c, start, end - start, type));
                start = Math.max(end, start + 1);
            }
        }
        return runs;
    }

    private Position preferredSpawn(Run run) {
        if (lastSwapTarget != null && run.contains(lastSwapTarget)) return lastSwapTarget;
        if (lastSwapStart != null && run.contains(lastSwapStart)) return lastSwapStart;
        return run.middle();
    }

    private static TileType strongerSpecial(TileType first, TileType second) {
        return specialStrength(first) >= specialStrength(second) ? first : second;
    }

    private static int specialStrength(TileType type) {
        return switch (type) {
            case MEGA_CORE -> 3;
            case BOMB -> 2;
            case LINE_HORIZONTAL, LINE_VERTICAL -> 1;
            default -> 0;
        };
    }

    public Set<Position> previewExpandedRemoval(MatchResult result) {
        Set<Position> expanded = new LinkedHashSet<>(result.remove());
        Queue<Position> queue = new ArrayDeque<>(expanded);
        Set<Position> processed = new HashSet<>();
        while (!queue.isEmpty()) {
            Position p = queue.poll();
            if (!inBounds(p.row(), p.col()) || !processed.add(p)) continue;
            int before = expanded.size();
            addVirtualSpecialEffect(grid[p.row()][p.col()], p, expanded);
            if (expanded.size() > before) {
                for (Position added : expanded) if (!processed.contains(added)) queue.add(added);
            }
        }
        return Set.copyOf(expanded);
    }

    private void addVirtualSpecialEffect(TileType type, Position origin, Set<Position> remove) {
        if (type == null) return;
        switch (type) {
            case LINE_HORIZONTAL -> addRow(origin.row(), remove);
            case LINE_VERTICAL -> addColumn(origin.col(), remove);
            case BOMB -> addRadius(origin, 1, remove);
            case MEGA_CORE -> forEachCell((r, c) -> { if (grid[r][c] != null) remove.add(new Position(r, c)); });
            default -> remove.add(origin);
        }
    }

    private void addRow(int row, Set<Position> remove) {
        if (row < 0 || row >= rows) return;
        for (int c = 0; c < cols; c++) if (grid[row][c] != null) remove.add(new Position(row, c));
    }

    private void addColumn(int col, Set<Position> remove) {
        if (col < 0 || col >= cols) return;
        for (int r = 0; r < rows; r++) if (grid[r][col] != null) remove.add(new Position(r, col));
    }

    private void addRadius(Position origin, int radius, Set<Position> remove) {
        for (int r = origin.row() - radius; r <= origin.row() + radius; r++) {
            for (int c = origin.col() - radius; c <= origin.col() + radius; c++) {
                if (inBounds(r, c) && (grid[r][c] != null || obstacles[r][c].blocksGravity())) {
                    remove.add(new Position(r, c));
                }
            }
        }
    }

    public record ApplyInfo(
            Map<TileType, Integer> removedCount,
            List<TileType> specialsCreated,
            Map<ObstacleType, Integer> obstaclesCleared,
            Set<Position> removedPositions,
            boolean megaLikeBigWipe,
            int scoreGained
    ) {}

    public ApplyInfo applyMatchResult(MatchResult result, double multiplier) {
        Set<Position> targets = previewExpandedRemoval(result);
        Map<TileType, Integer> removedCount = new EnumMap<>(TileType.class);
        Map<ObstacleType, Integer> cleared = new EnumMap<>(ObstacleType.class);
        Set<Position> removedPositions = new LinkedHashSet<>();
        boolean megaWipe = targets.stream().anyMatch(p -> grid[p.row()][p.col()] == TileType.MEGA_CORE)
                || targets.size() >= rows * cols / 2;

        for (Position p : targets) {
            if (!inBounds(p.row(), p.col())) continue;
            ObstacleType obstacle = obstacles[p.row()][p.col()];
            if (obstacle.blocksGravity() && obstacle.isDamageable()) {
                damageObstacle(p, cleared);
                continue;
            }
            if (obstacle.protectsTile()) {
                damageObstacle(p, cleared);
                continue;
            }
            TileType type = grid[p.row()][p.col()];
            if (type != null) {
                removedCount.merge(type, 1, Integer::sum);
                grid[p.row()][p.col()] = null;
                removedPositions.add(p);
            }
        }

        Set<Position> adjacent = new HashSet<>();
        for (Position p : targets) {
            adjacent.add(new Position(p.row() - 1, p.col()));
            adjacent.add(new Position(p.row() + 1, p.col()));
            adjacent.add(new Position(p.row(), p.col() - 1));
            adjacent.add(new Position(p.row(), p.col() + 1));
        }
        for (Position p : adjacent) {
            if (inBounds(p.row(), p.col()) && obstacles[p.row()][p.col()].blocksGravity()
                    && obstacles[p.row()][p.col()].isDamageable()) {
                damageObstacle(p, cleared);
            }
        }

        List<TileType> specialsCreated = new ArrayList<>();
        for (Map.Entry<Position, TileType> entry : result.specialSpawns().entrySet()) {
            Position p = entry.getKey();
            if (obstacles[p.row()][p.col()].protectsTile()) {
                damageObstacle(p, cleared);
                if (obstacles[p.row()][p.col()].protectsTile()) continue;
            }
            if (!obstacles[p.row()][p.col()].blocksGravity()) {
                grid[p.row()][p.col()] = entry.getValue();
                specialsCreated.add(entry.getValue());
                removedPositions.remove(p);
            }
        }

        int removed = removedCount.values().stream().mapToInt(Integer::intValue).sum();
        int clearedCount = cleared.values().stream().mapToInt(Integer::intValue).sum();
        int rare = removedCount.entrySet().stream().filter(entry -> entry.getKey().isRare()).mapToInt(Map.Entry::getValue).sum();
        int gained = (int) Math.round((removed * 10 + rare * 25 + clearedCount * 15 + specialsCreated.size() * 20) * multiplier);
        score += gained;
        lastSwapStart = null;
        lastSwapTarget = null;
        return new ApplyInfo(Map.copyOf(removedCount), List.copyOf(specialsCreated), Map.copyOf(cleared),
                Set.copyOf(removedPositions), megaWipe, gained);
    }

    private void damageObstacle(Position p, Map<ObstacleType, Integer> cleared) {
        ObstacleType type = obstacles[p.row()][p.col()];
        if (!type.isDamageable()) return;
        obstacleHealth[p.row()][p.col()]--;
        if (obstacleHealth[p.row()][p.col()] <= 0) {
            obstacles[p.row()][p.col()] = ObstacleType.NONE;
            obstacleHealth[p.row()][p.col()] = 0;
            cleared.merge(type, 1, Integer::sum);
        }
    }

    public record TileMove(int fromRow, int fromCol, int toRow, int toCol, TileType type) {}
    public record Spawn(int row, int col, TileType type) {}
    public record FallStep(List<TileMove> moves, List<Spawn> spawns, List<Position> deliveries) {}

    public FallStep settle() {
        List<TileMove> moves = new ArrayList<>();
        List<Spawn> spawns = new ArrayList<>();
        List<Position> deliveries = new ArrayList<>();
        settleColumns(moves, spawns);

        for (int c = 0; c < cols; c++) {
            if (grid[rows - 1][c] == TileType.DELIVERY_CRATE && !obstacles[rows - 1][c].blocksGravity()) {
                grid[rows - 1][c] = null;
                deliveries.add(new Position(rows - 1, c));
            }
        }
        if (!deliveries.isEmpty()) settleColumns(moves, spawns);
        applyConveyors(moves);
        return new FallStep(List.copyOf(moves), List.copyOf(spawns), List.copyOf(deliveries));
    }

    private void settleColumns(List<TileMove> moves, List<Spawn> spawns) {
        for (int c = 0; c < cols; c++) {
            int segmentStart = 0;
            for (int r = 0; r <= rows; r++) {
                if (r == rows || obstacles[r][c].blocksGravity()) {
                    settleSegment(c, segmentStart, r - 1, moves, spawns);
                    segmentStart = r + 1;
                }
            }
        }
    }

    private void settleSegment(int col, int top, int bottom, List<TileMove> moves, List<Spawn> spawns) {
        if (top > bottom) return;
        List<Position> sources = new ArrayList<>();
        List<TileType> kept = new ArrayList<>();
        for (int r = bottom; r >= top; r--) {
            if (grid[r][col] != null) {
                sources.add(new Position(r, col));
                kept.add(grid[r][col]);
            }
            grid[r][col] = null;
        }

        int write = bottom;
        for (int i = 0; i < kept.size(); i++) {
            TileType type = kept.get(i);
            Position from = sources.get(i);
            grid[write][col] = type;
            if (from.row() != write) moves.add(new TileMove(from.row(), col, write, col, type));
            write--;
        }
        while (write >= top) {
            TileType type = randomBasic();
            grid[write][col] = type;
            spawns.add(new Spawn(write, col, type));
            write--;
        }
    }

    private void applyConveyors(List<TileMove> moves) {
        for (int r = 0; r < rows; r++) {
            int start = 0;
            while (start < cols) {
                ObstacleType type = obstacles[r][start];
                if (!type.isConveyor()) { start++; continue; }
                int end = start + 1;
                while (end < cols && obstacles[r][end] == type) end++;
                if (end - start > 1) rotateSegment(r, start, end - 1, type, moves);
                start = end;
            }
        }
    }

    private void rotateSegment(int row, int start, int end, ObstacleType direction, List<TileMove> moves) {
        TileType[] before = new TileType[end - start + 1];
        for (int c = start; c <= end; c++) before[c - start] = grid[row][c];
        for (int c = start; c <= end; c++) {
            int source = direction == ObstacleType.CONVEYOR_LEFT
                    ? (c == end ? start : c + 1)
                    : (c == start ? end : c - 1);
            grid[row][c] = before[source - start];
            if (grid[row][c] != null && source != c) moves.add(new TileMove(row, source, row, c, grid[row][c]));
        }
    }

    public Optional<Swap> findHint() {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (c + 1 < cols && testSwapForMatch(r, c, r, c + 1)) {
                    return Optional.of(new Swap(new Position(r, c), new Position(r, c + 1)));
                }
                if (r + 1 < rows && testSwapForMatch(r, c, r + 1, c)) {
                    return Optional.of(new Swap(new Position(r, c), new Position(r + 1, c)));
                }
            }
        }
        return Optional.empty();
    }

    public record Swap(Position first, Position second) {}

    public boolean hasPossibleMoves() { return findHint().isPresent(); }

    private boolean testSwapForMatch(int r1, int c1, int r2, int c2) {
        if (!isMovable(r1, c1) || !isMovable(r2, c2)) return false;
        TileType first = grid[r1][c1];
        TileType second = grid[r2][c2];
        if (first.isSpecial() && second.isSpecial()) return true;
        if ((first == TileType.MEGA_CORE && second.isMatchable()) ||
                (second == TileType.MEGA_CORE && first.isMatchable())) return true;
        Position a = new Position(r1, c1);
        Position b = new Position(r2, c2);
        swapCells(a, b);
        boolean valid = !detectMatches().remove().isEmpty() || !detectMatches().specialSpawns().isEmpty();
        swapCells(a, b);
        return valid;
    }

    public void shuffleUntilPlayable() {
        List<Position> positions = new ArrayList<>();
        forEachCell((r, c) -> {
            TileType type = grid[r][c];
            if (type != null && type.isMatchable() && !obstacles[r][c].blocksSwap()) positions.add(new Position(r, c));
        });
        for (int attempt = 0; attempt < 500; attempt++) {
            for (Position p : positions) grid[p.row()][p.col()] = randomBasic();
            if (detectMatches().remove().isEmpty() && findHint().isPresent()) return;
        }
        placeRandomSpecial(TileType.BOMB);
    }

    public MatchResult hammer(int row, int col) {
        if (!inBounds(row, col)) return new MatchResult(Set.of(), Map.of());
        return new MatchResult(Set.of(new Position(row, col)), Map.of());
    }

    public void placeRandomSpecial(TileType type) {
        List<Position> cells = new ArrayList<>();
        forEachCell((r, c) -> {
            if (grid[r][c] != null && grid[r][c].isMatchable() && !obstacles[r][c].blocksSwap()) {
                cells.add(new Position(r, c));
            }
        });
        if (cells.isEmpty()) return;
        Position p = cells.get(random.nextInt(cells.size()));
        grid[p.row()][p.col()] = type;
    }

    public TurnEvent afterTurn() {
        if (turnsPlayed <= 0 || modifierAppliedTurn == turnsPlayed) return new TurnEvent("", List.of());
        modifierAppliedTurn = turnsPlayed;
        List<String> messages = new ArrayList<>();
        List<Position> changed = new ArrayList<>();

        applyPortalEffect(messages, changed);
        applyUnstableCells(messages, changed);
        applyTapeGenerators(messages, changed);

        if (modifier == LevelModifier.SHIFTING_CONVEYORS) {
            forEachCell((r, c) -> {
                if (obstacles[r][c] == ObstacleType.CONVEYOR_LEFT) obstacles[r][c] = ObstacleType.CONVEYOR_RIGHT;
                else if (obstacles[r][c] == ObstacleType.CONVEYOR_RIGHT) obstacles[r][c] = ObstacleType.CONVEYOR_LEFT;
            });
            messages.add("Конвейеры сменили направление");
        }
        if ((modifier == LevelModifier.PURPLE_STORM && turnsPlayed % 3 == 0)
                || (modifier == LevelModifier.STORM_SURGE && turnsPlayed % 2 == 0)) {
            List<Position> candidates = new ArrayList<>();
            forEachCell((r, c) -> {
                if (grid[r][c] != null && grid[r][c].isMatchable() && grid[r][c] != TileType.PURPLE_CORE) {
                    candidates.add(new Position(r, c));
                }
            });
            Collections.shuffle(candidates, random);
            for (int i = 0; i < Math.min(2, candidates.size()); i++) {
                Position p = candidates.get(i);
                grid[p.row()][p.col()] = modifier == LevelModifier.STORM_SURGE ? TileType.STORM_CRYSTAL : TileType.PURPLE_CORE;
                changed.add(p);
            }
            messages.add("Шторм создал фиолетовые ядра");
        }
        if (modifier == LevelModifier.FRAGILE_CARGO && turnsPlayed % 4 == 0) {
            List<Position> candidates = new ArrayList<>();
            forEachCell((r, c) -> {
                if (obstacles[r][c] == ObstacleType.NONE && grid[r][c] != null) candidates.add(new Position(r, c));
            });
            if (!candidates.isEmpty()) {
                Position p = candidates.get(random.nextInt(candidates.size()));
                setObstacle(p.row(), p.col(), ObstacleType.TAPE, 1);
                messages.add("Хрупкий груз снова затянуло скотчем");
                changed.add(p);
            }
        }
        if (modifier == LevelModifier.LOCKDOWN && turnsPlayed % 5 == 0) {
            List<Position> candidates = new ArrayList<>();
            forEachCell((r, c) -> {
                if (obstacles[r][c] == ObstacleType.NONE && grid[r][c] != null) candidates.add(new Position(r, c));
            });
            if (!candidates.isEmpty()) {
                Position p = candidates.get(random.nextInt(candidates.size()));
                setObstacle(p.row(), p.col(), ObstacleType.LOCK, 1);
                messages.add("Протокол заблокировал новую ячейку");
                changed.add(p);
            }
        }
        if (modifier == LevelModifier.BOSS_SHIFT && turnsPlayed % 4 == 0) {
            List<Position> candidates = new ArrayList<>();
            forEachCell((r, c) -> {
                if (obstacles[r][c] == ObstacleType.NONE && grid[r][c] != null) candidates.add(new Position(r, c));
            });
            Collections.shuffle(candidates, random);
            int count = turnsPlayed >= 12 ? 2 : 1;
            for (int i = 0; i < Math.min(count, candidates.size()); i++) {
                Position p = candidates.get(i);
                setObstacle(p.row(), p.col(), turnsPlayed >= 8 ? ObstacleType.LOCK : ObstacleType.TAPE, 1);
                changed.add(p);
            }
            if (!candidates.isEmpty()) messages.add(turnsPlayed >= 12 ? "Босс перешёл в третью фазу" : "Босс усилил защиту");
        }
        if (modifier == LevelModifier.PROCEDURAL_RIFT && turnsPlayed % 3 == 0) {
            int event = random.nextInt(3);
            if (event == 0) {
                placeRandomSpecial(random.nextBoolean() ? TileType.BOMB : TileType.LINE_VERTICAL);
                messages.add("Разлом создал спецфишку");
            } else if (event == 1) {
                addMoves(1);
                messages.add("Разлом вернул один ход");
            } else {
                List<Position> candidates = new ArrayList<>();
                forEachCell((r, c) -> { if (grid[r][c] != null && grid[r][c].isMatchable()) candidates.add(new Position(r, c)); });
                if (!candidates.isEmpty()) {
                    Position p = candidates.get(random.nextInt(candidates.size()));
                    grid[p.row()][p.col()] = TileType.MIRROR_CRATE;
                    changed.add(p);
                    messages.add("Разлом создал зеркальный груз");
                }
            }
        }
        return new TurnEvent(String.join(". ", messages), List.copyOf(new LinkedHashSet<>(changed)));
    }

    private void applyPortalEffect(List<String> messages, List<Position> changed) {
        List<Position> portals = new ArrayList<>();
        forEachCell((r, c) -> { if (obstacles[r][c] == ObstacleType.PORTAL && grid[r][c] != null) portals.add(new Position(r, c)); });
        if (portals.size() < 2) return;
        Position first = portals.get(0);
        Position second = portals.get(1);
        swapCells(first, second);
        changed.add(first);
        changed.add(second);
        messages.add("Порталы переместили груз");
    }

    private void applyUnstableCells(List<String> messages, List<Position> changed) {
        if (turnsPlayed % 2 != 0) return;
        int before = changed.size();
        forEachCell((r, c) -> {
            if (obstacles[r][c] == ObstacleType.UNSTABLE_CELL && grid[r][c] != null
                    && grid[r][c] != TileType.DELIVERY_CRATE) {
                grid[r][c] = randomBasic();
                changed.add(new Position(r, c));
            }
        });
        if (changed.size() > before) messages.add("Нестабильные клетки изменились");
    }

    private void applyTapeGenerators(List<String> messages, List<Position> changed) {
        if (turnsPlayed % 3 != 0) return;
        List<Position> generators = new ArrayList<>();
        forEachCell((r, c) -> { if (obstacles[r][c] == ObstacleType.TAPE_GENERATOR) generators.add(new Position(r, c)); });
        for (Position generator : generators) {
            List<Position> around = List.of(
                    new Position(generator.row() - 1, generator.col()), new Position(generator.row() + 1, generator.col()),
                    new Position(generator.row(), generator.col() - 1), new Position(generator.row(), generator.col() + 1));
            List<Position> candidates = around.stream().filter(p -> inBounds(p.row(), p.col()))
                    .filter(p -> obstacles[p.row()][p.col()] == ObstacleType.NONE && grid[p.row()][p.col()] != null).toList();
            if (!candidates.isEmpty()) {
                Position p = candidates.get(random.nextInt(candidates.size()));
                setObstacle(p.row(), p.col(), ObstacleType.TAPE, 1);
                changed.add(p);
            }
        }
        if (!generators.isEmpty()) messages.add("Генератор выпустил скотч");
    }

    public record TurnEvent(String message, List<Position> changed) {}

    private void swapCells(Position first, Position second) {
        TileType tmp = grid[first.row()][first.col()];
        grid[first.row()][first.col()] = grid[second.row()][second.col()];
        grid[second.row()][second.col()] = tmp;
    }

    private boolean inBounds(int row, int col) {
        return row >= 0 && row < rows && col >= 0 && col < cols;
    }

    private List<Position> allCells() {
        List<Position> result = new ArrayList<>();
        forEachCell((r, c) -> result.add(new Position(r, c)));
        return result;
    }

    private void forEachCell(CellConsumer consumer) {
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) consumer.accept(r, c);
    }

    @FunctionalInterface
    private interface CellConsumer { void accept(int row, int col); }

    void clearForTesting() {
        forEachCell((r, c) -> {
            grid[r][c] = null;
            obstacles[r][c] = ObstacleType.NONE;
            obstacleHealth[r][c] = 0;
        });
        pendingRemove = null;
        score = 0;
        turnsPlayed = 0;
        modifierAppliedTurn = -1;
    }

    void setTileForTesting(int row, int col, TileType type) { grid[row][col] = type; }
    void setObstacleForTesting(int row, int col, ObstacleType type, int health) { setObstacle(row, col, type, health); }
}
