package purpleshift.core;

import java.util.Map;

public final class BossMission implements Mission {
    private final String bossName;
    private final int required;
    private int damage;

    public BossMission(String bossName, int health) {
        this.bossName = bossName;
        this.required = health;
    }

    @Override public void onTilesRemoved(Map<TileType, Integer> removedCount) {
        damage += removedCount.values().stream().mapToInt(Integer::intValue).sum();
    }
    @Override public void onSpecialCreated(TileType specialType) { damage += 4; }
    @Override public int progress() { return damage; }
    @Override public int required() { return required; }
    @Override public String objective() { return "Остановить: " + bossName; }
}
