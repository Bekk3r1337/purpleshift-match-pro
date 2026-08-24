package purpleshift.core;

import java.time.LocalDate;

public final class GameSession {
    private final LevelDefinition definition;
    private final Level level;
    private final Board board;
    private final long boardSeed;
    private final GameProgress progress;
    private final GameMode mode;
    private int removedTiles;
    private int delivered;

    public GameSession(LevelDefinition definition, GameProgress progress, boolean daily, Perk carryPerk) {
        this(definition, progress, daily ? GameMode.DAILY : GameMode.CAMPAIGN, carryPerk);
    }

    public GameSession(LevelDefinition definition, GameProgress progress, GameMode mode, Perk carryPerk) {
        this.definition = definition;
        this.progress = progress;
        this.mode = mode == null ? GameMode.CAMPAIGN : mode;
        this.level = definition.createSession();
        long seed = switch (this.mode) {
            case DAILY -> LocalDate.now().toEpochDay();
            case WEEKLY -> LocalDate.now().get(java.time.temporal.WeekFields.ISO.weekOfWeekBasedYear()) * 10_000L
                    + LocalDate.now().getYear();
            case EXPEDITION -> definition.number() * 31L + LocalDate.now().toEpochDay();
            default -> System.nanoTime();
        };
        this.boardSeed = seed;
        this.board = new Board(8, 8, seed);
        int baseMoves = definition.moves() + progress.perkLevel(PersistentPerk.EXTRA_MOVES)
                + progress.baseLevel(BaseUpgrade.CONTROL_ROOM);
        if (this.mode == GameMode.ENDLESS) baseMoves = 9_999;
        board.setMoves(baseMoves);
        board.configure(definition);
        for (int i = 0; i < progress.perkLevel(PersistentPerk.START_SPECIAL); i++) {
            board.placeRandomSpecial(i % 2 == 0 ? TileType.BOMB : TileType.LINE_HORIZONTAL);
        }
        applyCarryPerk(carryPerk);
    }

    private void applyCarryPerk(Perk perk) {
        if (perk == null) return;
        switch (perk) {
            case PLUS_MOVES_3 -> board.addMoves(3);
            case START_BOMB -> board.placeRandomSpecial(TileType.BOMB);
            case START_LINE -> board.placeRandomSpecial(TileType.LINE_HORIZONTAL);
            case START_MEGA -> board.placeRandomSpecial(TileType.MEGA_CORE);
            case HAMMER_REFILL -> progress.grantBooster(BoosterType.HAMMER, 1);
        }
    }

    public LevelDefinition definition() { return definition; }
    public Level level() { return level; }
    public Board board() { return board; }
    public boolean daily() { return mode == GameMode.DAILY; }
    public GameMode mode() { return mode; }
    public long boardSeed() { return boardSeed; }
    public int removedTiles() { return removedTiles; }
    public int delivered() { return delivered; }

    public double comboMultiplier(int depth) {
        double base = depth <= 0 ? 1.0 : depth == 1 ? 1.2 : depth == 2 ? 1.5 : 2.0;
        double permanent = progress.perkLevel(PersistentPerk.COMBO_POWER) * 0.1 * Math.max(1, depth);
        double stormLab = definition.modifier() == LevelModifier.PURPLE_STORM
                || definition.modifier() == LevelModifier.STORM_SURGE
                ? progress.baseLevel(BaseUpgrade.STORM_LAB) * 0.05 : 0;
        double night = definition.modifier() == LevelModifier.NIGHT_SHIFT ? 0.15 : 0;
        return base + permanent + stormLab + night;
    }

    public void acceptApplyInfo(Board.ApplyInfo info, int cascadeDepth) {
        removedTiles += info.removedCount().values().stream().mapToInt(Integer::intValue).sum();
        for (Mission mission : level.getMissions()) {
            mission.onTilesRemoved(info.removedCount());
            mission.onObstaclesCleared(info.obstaclesCleared());
            mission.onCombo(cascadeDepth);
            for (TileType special : info.specialsCreated()) mission.onSpecialCreated(special);
            mission.onScoreChanged(board.getScore());
        }
    }

    public void acceptFallStep(Board.FallStep step) {
        delivered += step.deliveries().size();
        for (Mission mission : level.getMissions()) {
            mission.onDelivered(step.deliveries().size());
            mission.onScoreChanged(board.getScore());
        }
    }
}
