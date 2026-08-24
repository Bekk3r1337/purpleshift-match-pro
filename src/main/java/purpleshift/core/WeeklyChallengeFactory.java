package purpleshift.core;

import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.List;
import java.util.Random;

public final class WeeklyChallengeFactory {
    private WeeklyChallengeFactory() {}

    public static String key(LocalDate date) {
        int week = date.get(WeekFields.ISO.weekOfWeekBasedYear());
        int year = date.get(WeekFields.ISO.weekBasedYear());
        return year + "-W" + String.format(java.util.Locale.ROOT, "%02d", week);
    }

    public static LevelDefinition create(LocalDate date) {
        String key = key(date);
        Random random = new Random(key.hashCode());
        ObstacleType[] types = {ObstacleType.PORTAL, ObstacleType.TAPE_GENERATOR,
                ObstacleType.TRASH_COMPACTOR, ObstacleType.UNSTABLE_CELL};
        ObstacleType obstacle = types[random.nextInt(types.length)];
        List<ObstaclePlan> plans = obstacle.isDamageable()
                ? List.of(new ObstaclePlan(obstacle, 4, obstacle == ObstacleType.TRASH_COMPACTOR ? 3 : 2))
                : List.of(new ObstaclePlan(obstacle, obstacle == ObstacleType.PORTAL ? 2 : 8, 1));
        List<MissionSpec> missions = obstacle.isDamageable()
                ? List.of(MissionSpec.obstacle(obstacle, 4), MissionSpec.combo(2, 3), MissionSpec.score(2500))
                : List.of(MissionSpec.delivery(4), MissionSpec.combo(2, 3), MissionSpec.score(2500));
        return new LevelDefinition(20_000 + Math.abs(key.hashCode() % 9_000), "Испытание " + key,
                "Недельный маршрут", "Единая сложная смена на всю неделю.",
                "Бюро фиксирует один устойчивый маршрут разлома. До конца недели его можно изучать повторно.",
                27, missions, plans, obstacle.isDamageable() ? 0 : 4, LevelModifier.PROCEDURAL_RIFT);
    }
}
