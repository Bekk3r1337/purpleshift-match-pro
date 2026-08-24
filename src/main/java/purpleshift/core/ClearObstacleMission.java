package purpleshift.core;

import java.util.Map;

public final class ClearObstacleMission implements Mission {
    private final ObstacleType target;
    private final int required;
    private int progress;

    public ClearObstacleMission(ObstacleType target, int required) {
        this.target = target;
        this.required = required;
    }

    @Override public void onObstaclesCleared(Map<ObstacleType, Integer> cleared) {
        progress += cleared.getOrDefault(target, 0);
    }
    @Override public int progress() { return progress; }
    @Override public int required() { return required; }
    @Override public String objective() { return "Очистить: " + target.label(); }
}
