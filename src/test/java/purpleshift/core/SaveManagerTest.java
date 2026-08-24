package purpleshift.core;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SaveManagerTest {
    @TempDir Path temp;

    @Test
    void progressRoundTripsWithSettingsStatsAndCollections() {
        Path save = temp.resolve("save.properties");
        GameProgress original = new GameProgress();
        original.setUnlockedLevel(12);
        original.setPerkTokens(7);
        original.setMusicVolume(.25);
        original.setSfxVolume(.4);
        original.setFullscreen(false);
        original.setAnimationSpeed(1.8);
        original.setColorblindMode(true);
        original.setTutorialCompleted(true);
        original.setSupplyCredits(700);
        original.addRoutePoint(StoryRoute.PEOPLE);
        original.unlockCodex(CodexEntry.FIRST_CORE);
        original.setPerkLevel(PersistentPerk.COMBO_POWER, 2);
        original.setBoosterCount(BoosterType.HAMMER, 9);
        original.unlockAchievement("FIRST_WIN");
        original.recordVictory(11, 3456, 70, 3, true, false);

        SaveManager.save(save, original);
        GameProgress loaded = SaveManager.load(save);

        assertEquals(12, loaded.unlockedLevel());
        assertEquals(8, loaded.perkTokens());
        assertEquals(.25, loaded.musicVolume(), .0001);
        assertEquals(.4, loaded.sfxVolume(), .0001);
        assertFalse(loaded.fullscreen());
        assertEquals(1.8, loaded.animationSpeed(), .0001);
        assertTrue(loaded.colorblindMode());
        assertTrue(loaded.tutorialCompleted());
        assertTrue(loaded.hasCodex(CodexEntry.FIRST_CORE));
        assertEquals(StoryRoute.PEOPLE, loaded.dominantRoute());
        assertEquals(2, loaded.perkLevel(PersistentPerk.COMBO_POWER));
        assertEquals(9, loaded.boosterCount(BoosterType.HAMMER));
        assertTrue(loaded.isAchievementUnlocked("FIRST_WIN"));
        assertEquals(3456, loaded.bestScore(11));
        assertEquals(1, loaded.gamesWon());
        assertEquals(1, loaded.leaderboard().size());
    }

    @Test
    void secondSaveCreatesRecoverableBackup() {
        Path save = temp.resolve("save.properties");
        SaveManager.save(save, new GameProgress());
        SaveManager.save(save, new GameProgress());
        assertTrue(Files.exists(temp.resolve("save.properties.bak")));
    }

    @Test
    void damagedPrimaryAutomaticallyRestoresVerifiedBackup() throws Exception {
        Path save = temp.resolve("save.properties");
        GameProgress first = new GameProgress();
        first.setUnlockedLevel(5);
        SaveManager.save(save, first);
        GameProgress second = new GameProgress();
        second.setUnlockedLevel(9);
        SaveManager.save(save, second);
        Files.writeString(save, Files.readString(save).replace("progress.unlockedLevel=9", "progress.unlockedLevel=99"));
        GameProgress recovered = SaveManager.loadRecovering(save);
        assertEquals(5, recovered.unlockedLevel());
        assertTrue(Files.exists(save));
    }

    @Test
    void malformedValuesFallBackInsteadOfCrashing() throws Exception {
        Path save = temp.resolve("broken.properties");
        Files.writeString(save, "progress.unlockedLevel=oops\nsettings.musicVolume=NaN\nleaderboard.count=-99\n");
        GameProgress loaded = SaveManager.load(save);
        assertEquals(1, loaded.unlockedLevel());
        assertEquals(.6, loaded.musicVolume(), .0001);
        assertTrue(loaded.leaderboard().isEmpty());
    }

    @Test
    void verifiedCloudPayloadRoundTrips() {
        GameProgress original = new GameProgress();
        original.setUnlockedLevel(44);
        original.setSupplyCredits(321);
        String payload = SaveManager.exportPayload(original);
        GameProgress restored = SaveManager.importPayload(payload);
        assertEquals(44, restored.unlockedLevel());
        assertEquals(321, restored.supplyCredits());
    }
}
