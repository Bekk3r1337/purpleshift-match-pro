package purpleshift.core;

import java.util.List;

public final class EndlessModeFactory {
    private EndlessModeFactory() {}

    public static LevelDefinition create() {
        return new LevelDefinition(30_001, "Бесконечная ночная смена", "Испытания",
                "Играй без лимита обычных ходов и заверши смену, когда захочешь.",
                "Терминал больше не показывает время окончания смены.",
                9_999, List.of(MissionSpec.score(Integer.MAX_VALUE)),
                List.of(new ObstaclePlan(ObstacleType.UNSTABLE_CELL, 6, 1),
                        new ObstaclePlan(ObstacleType.PORTAL, 2, 1)), 0, LevelModifier.NIGHT_SHIFT);
    }
}
