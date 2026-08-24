package purpleshift.core;

import java.util.Map;

public interface Mission {
    default void onTilesRemoved(Map<TileType, Integer> removedCount) {}
    default void onSpecialCreated(TileType specialType) {}
    default void onCombo(int depth) {}
    default void onObstaclesCleared(Map<ObstacleType, Integer> cleared) {}
    default void onDelivered(int count) {}
    default void onScoreChanged(int score) {}

    int progress();
    int required();
    String objective();

    default boolean isCompleted() { return progress() >= required(); }

    default double completionRatio() {
        return Math.min(1.0, (double) progress() / Math.max(1, required()));
    }

    default String getText() {
        int value = Math.min(progress(), required());
        int filled = (int) Math.round(completionRatio() * 10);
        StringBuilder bar = new StringBuilder("[");
        for (int i = 0; i < 10; i++) bar.append(i < filled ? "■" : "□");
        bar.append("] ").append(value).append('/').append(required());
        return (isCompleted() ? "✅ " : "") + objective() + "  " + bar;
    }
}
