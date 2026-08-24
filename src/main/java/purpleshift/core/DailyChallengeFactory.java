package purpleshift.core;

import java.time.LocalDate;
import java.util.List;
import java.util.Random;

public final class DailyChallengeFactory {
    private DailyChallengeFactory() {}

    public static LevelDefinition create(LocalDate date) {
        Random random = new Random(date.toEpochDay());
        TileType target = new TileType[] {
                TileType.GOFRA, TileType.PURPLE_BOX, TileType.BARCODE,
                TileType.ROHLYA, TileType.VEST, TileType.FORM
        }[random.nextInt(6)];
        ObstacleType obstacle = new ObstacleType[] {
                ObstacleType.TAPE, ObstacleType.ICE, ObstacleType.LOCK,
                ObstacleType.DAMAGED_BOX
        }[random.nextInt(4)];
        int count = 7 + random.nextInt(5);
        int health = obstacle == ObstacleType.ICE || obstacle == ObstacleType.DAMAGED_BOX ? 2 : 1;

        return new LevelDefinition(
                10_000 + date.getDayOfYear(),
                "Ежедневная смена " + date,
                "Ежедневное испытание",
                "Одинаковое испытание для всех игроков в течение дня.",
                "В терминале появился заказ с сегодняшней датой и фиолетовой печатью.",
                22,
                List.of(MissionSpec.remove(target, 18), MissionSpec.obstacle(obstacle, count), MissionSpec.score(1300)),
                List.of(new ObstaclePlan(obstacle, count, health)),
                0,
                random.nextBoolean() ? LevelModifier.PURPLE_STORM : LevelModifier.NONE
        );
    }
}
