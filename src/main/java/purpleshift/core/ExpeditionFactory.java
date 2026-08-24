package purpleshift.core;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class ExpeditionFactory {
    private ExpeditionFactory() {}

    public static LevelDefinition create(LocalDate date, int risk) {
        int safeRisk = Math.max(1, Math.min(5, risk));
        Random random = new Random(date.toEpochDay() * 31 + safeRisk);
        ObstacleType[] pool = {ObstacleType.ICE, ObstacleType.LOCK, ObstacleType.TRASH_COMPACTOR,
                ObstacleType.TAPE_GENERATOR, ObstacleType.UNSTABLE_CELL, ObstacleType.PORTAL};
        List<ObstaclePlan> plans = new ArrayList<>();
        for (int i = 0; i < 2 + safeRisk / 2; i++) {
            ObstacleType type = pool[random.nextInt(pool.length)];
            int count = type == ObstacleType.PORTAL ? 2 : 2 + safeRisk;
            int health = type == ObstacleType.TRASH_COMPACTOR ? 3 : type.isDamageable() ? 2 : 1;
            plans.add(new ObstaclePlan(type, count, health));
        }
        return new LevelDefinition(40_000 + safeRisk, "Экспедиция риска " + safeRisk, "Разлом",
                "Процедурная смена. Чем выше риск, тем больше награда базы.",
                "Координаты маршрута меняются каждый день. Бюро не гарантирует обратный путь.",
                26 - safeRisk, List.of(MissionSpec.score(1400 + safeRisk * 450),
                        MissionSpec.combo(Math.min(3, 1 + safeRisk / 2), 1 + safeRisk / 2)),
                plans, 0, LevelModifier.PROCEDURAL_RIFT);
    }
}
