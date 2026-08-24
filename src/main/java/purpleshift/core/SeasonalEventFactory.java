package purpleshift.core;

import java.time.LocalDate;
import java.util.List;

public final class SeasonalEventFactory {
    private SeasonalEventFactory() {}

    public static LevelDefinition create(LocalDate date) {
        int season = date.getMonthValue() / 3 % 4;
        return switch (season) {
            case 0 -> event(60_001, "Ледяной протокол", "Зимнее событие", TileType.BARCODE,
                    ObstacleType.ICE, LevelModifier.STORM_SURGE);
            case 1 -> event(60_002, "Весенний аудит", "Весеннее событие", TileType.FORM,
                    ObstacleType.LOCK, LevelModifier.LOCKDOWN);
            case 2 -> event(60_003, "Горячая отгрузка", "Летнее событие", TileType.ROHLYA,
                    ObstacleType.DAMAGED_BOX, LevelModifier.FRAGILE_CARGO);
            default -> event(60_004, "Ночная инвентаризация", "Осеннее событие", TileType.VEST,
                    ObstacleType.TAPE_GENERATOR, LevelModifier.NIGHT_SHIFT);
        };
    }

    private static LevelDefinition event(int number, String title, String zone, TileType target,
                                         ObstacleType obstacle, LevelModifier modifier) {
        int health = obstacle == ObstacleType.ICE || obstacle == ObstacleType.DAMAGED_BOX ? 2 : 2;
        return new LevelDefinition(number, title, zone,
                "Тематическая смена текущего сезона с отдельной записью в рейтинге.",
                "Бюро открывает временный маршрут. После смены он исчезнет до следующего сезона.",
                25, List.of(MissionSpec.remove(target, 22), MissionSpec.obstacle(obstacle, 7), MissionSpec.score(2000)),
                List.of(new ObstaclePlan(obstacle, 7, health)), 0, modifier);
    }
}
