package purpleshift.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LevelCodecTest {
    @TempDir Path temp;

    @Test
    void customLevelRoundTripsWithoutJavaCode() throws Exception {
        LevelDefinition original = new LevelDefinition(50_001, "Тестовый разлом", "Редактор", "Описание", "Сюжет", 19,
                List.of(MissionSpec.score(1800), MissionSpec.obstacle(ObstacleType.TRASH_COMPACTOR, 3)),
                List.of(new ObstaclePlan(ObstacleType.TRASH_COMPACTOR, 3, 3), new ObstaclePlan(ObstacleType.PORTAL, 2, 1)),
                0, LevelModifier.PROCEDURAL_RIFT);
        Path file = temp.resolve("test.pslevel");
        LevelCodec.save(file, original);
        assertEquals(original, LevelCodec.load(file));
    }

    @Test
    void replayHashChangesWithActionsAndIsStable() {
        RunReplay replay = new RunReplay(42);
        String empty = replay.verificationHash();
        replay.swap(1, 2, 1, 3);
        String withMove = replay.verificationHash();
        assertNotEquals(empty, withMove);
        assertEquals(withMove, replay.verificationHash());
    }
}
