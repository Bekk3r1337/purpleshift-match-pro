package purpleshift.core;

import java.time.LocalDate;

public final class GameSession {
    private final LevelDefinition definition;
    private final Level level;
    private final Board board;
    private final GameProgress progress;
    private final boolean daily;
    private int removedTiles;
    private int delivered;

    public GameSession(LevelDefinition definition, GameProgress progress, boolean daily, Perk carryPerk) {
        this.definition = definition;
        this.progress = progress;
        this.daily = daily;
        this.level = definition.createSession();
        long seed = daily ? LocalDate.now().toEpochDay() : System.nanoTime();
        this.board = new Board(8, 8, seed);
        board.setMoves(definition.moves() + progress.perkLevel(PersistentPerk.EXTRA_MOVES));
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
    public boolean daily() { return daily; }
    public int removedTiles() { return removedTiles; }
    public int delivered() { return delivered; }

    public double comboMultiplier(int depth) {
        double base = depth <= 0 ? 1.0 : depth == 1 ? 1.2 : depth == 2 ? 1.5 : 2.0;
        return base + progress.perkLevel(PersistentPerk.COMBO_POWER) * 0.1 * Math.max(1, depth);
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
