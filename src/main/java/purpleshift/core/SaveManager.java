package purpleshift.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

public final class SaveManager {
    private static final String VERSION = "2";
    private static final String OVERRIDE_PROPERTY = "purpleshift.save.path";

    private SaveManager() {}

    public static GameProgress loadProgress() {
        Path path = savePath();
        if (Files.exists(path)) return load(path);
        GameProgress migrated = migrateLegacy();
        saveProgress(migrated);
        return migrated;
    }

    public static void saveProgress(GameProgress progress) { save(savePath(), progress); }

    public static Path savePath() {
        String override = System.getProperty(OVERRIDE_PROPERTY);
        if (override != null && !override.isBlank()) return Path.of(override);
        return Path.of(System.getProperty("user.home"), ".purpleshift", "save-v2.properties");
    }

    static GameProgress load(Path path) {
        GameProgress progress = new GameProgress();
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) {
            properties.load(input);
            readProperties(properties, progress);
        } catch (IOException | RuntimeException error) {
            System.err.println("PurpleShift: save could not be loaded: " + error.getMessage());
        }
        return progress;
    }

    static void save(Path path, GameProgress progress) {
        try {
            Path parent = path.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            Properties properties = writeProperties(progress);
            Path temp = path.resolveSibling(path.getFileName() + ".tmp");
            Path backup = path.resolveSibling(path.getFileName() + ".bak");
            try (OutputStream output = Files.newOutputStream(temp)) {
                properties.store(output, "PurpleShift Match PRO save v" + VERSION);
            }
            if (Files.exists(path)) Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException error) {
            System.err.println("PurpleShift: save could not be written: " + error.getMessage());
        }
    }

    private static Properties writeProperties(GameProgress p) {
        Properties out = new Properties();
        out.setProperty("save.version", VERSION);
        out.setProperty("progress.unlockedLevel", Integer.toString(p.unlockedLevel()));
        out.setProperty("progress.perkTokens", Integer.toString(p.perkTokens()));
        out.setProperty("settings.musicVolume", Double.toString(p.musicVolume()));
        out.setProperty("settings.sfxVolume", Double.toString(p.sfxVolume()));
        out.setProperty("settings.musicEnabled", Boolean.toString(p.musicEnabled()));
        out.setProperty("settings.fullscreen", Boolean.toString(p.fullscreen()));

        for (BoosterType type : BoosterType.values()) {
            out.setProperty("booster." + type.name(), Integer.toString(p.boosterCount(type)));
        }
        for (PersistentPerk perk : PersistentPerk.values()) {
            out.setProperty("perk." + perk.name(), Integer.toString(p.perkLevel(perk)));
        }
        for (var entry : p.bestScores().entrySet()) {
            out.setProperty("score.level." + entry.getKey(), Integer.toString(entry.getValue()));
        }
        for (var entry : p.dailyBestScores().entrySet()) {
            out.setProperty("score.daily." + entry.getKey(), Integer.toString(entry.getValue()));
        }
        out.setProperty("achievements", String.join(",", p.unlockedAchievements()));

        out.setProperty("stats.played", Integer.toString(p.gamesPlayed()));
        out.setProperty("stats.won", Integer.toString(p.gamesWon()));
        out.setProperty("stats.lost", Integer.toString(p.gamesLost()));
        out.setProperty("stats.currentStreak", Integer.toString(p.currentWinStreak()));
        out.setProperty("stats.bestStreak", Integer.toString(p.bestWinStreak()));
        out.setProperty("stats.totalScore", Long.toString(p.totalScore()));
        out.setProperty("stats.tilesRemoved", Long.toString(p.tilesRemoved()));
        out.setProperty("stats.deliveries", Integer.toString(p.deliveries()));
        out.setProperty("stats.bosses", Integer.toString(p.bossesDefeated()));

        List<GameProgress.ScoreEntry> scores = p.leaderboard();
        out.setProperty("leaderboard.count", Integer.toString(scores.size()));
        for (int i = 0; i < scores.size(); i++) {
            GameProgress.ScoreEntry entry = scores.get(i);
            out.setProperty("leaderboard." + i,
                    entry.epochSecond() + "|" + entry.mode().replace('|', '/') + "|" + entry.level() + "|" + entry.score());
        }
        return out;
    }

    private static void readProperties(Properties in, GameProgress p) {
        p.setUnlockedLevel(readInt(in, "progress.unlockedLevel", 1, 1, 9999));
        p.setPerkTokens(readInt(in, "progress.perkTokens", 0, 0, 9999));
        p.setMusicVolume(readDouble(in, "settings.musicVolume", 0.6));
        p.setSfxVolume(readDouble(in, "settings.sfxVolume", 1.0));
        p.setMusicEnabled(readBoolean(in, "settings.musicEnabled", true));
        p.setFullscreen(readBoolean(in, "settings.fullscreen", true));

        for (BoosterType type : BoosterType.values()) {
            p.setBoosterCount(type, readInt(in, "booster." + type.name(), p.boosterCount(type), 0, 999));
        }
        for (PersistentPerk perk : PersistentPerk.values()) {
            p.setPerkLevel(perk, readInt(in, "perk." + perk.name(), 0, 0, perk.maxLevel()));
        }
        for (String key : in.stringPropertyNames()) {
            if (key.startsWith("score.level.")) {
                int level = safeInt(key.substring("score.level.".length()), -1);
                int score = readInt(in, key, 0, 0, Integer.MAX_VALUE);
                p.putBestScore(level, score);
            } else if (key.startsWith("score.daily.")) {
                String date = key.substring("score.daily.".length());
                try {
                    LocalDate.parse(date);
                    p.putDailyBest(date, readInt(in, key, 0, 0, Integer.MAX_VALUE));
                } catch (RuntimeException ignored) {}
            }
        }

        String achievements = in.getProperty("achievements", "");
        Set<String> unlocked = new HashSet<>();
        Arrays.stream(achievements.split(",")).map(String::trim).filter(s -> !s.isEmpty()).forEach(unlocked::add);
        p.replaceAchievements(unlocked);

        p.setStats(
                readInt(in, "stats.played", 0, 0, Integer.MAX_VALUE),
                readInt(in, "stats.won", 0, 0, Integer.MAX_VALUE),
                readInt(in, "stats.lost", 0, 0, Integer.MAX_VALUE),
                readInt(in, "stats.currentStreak", 0, 0, Integer.MAX_VALUE),
                readInt(in, "stats.bestStreak", 0, 0, Integer.MAX_VALUE),
                readLong(in, "stats.totalScore", 0),
                readLong(in, "stats.tilesRemoved", 0),
                readInt(in, "stats.deliveries", 0, 0, Integer.MAX_VALUE),
                readInt(in, "stats.bosses", 0, 0, Integer.MAX_VALUE)
        );

        int count = readInt(in, "leaderboard.count", 0, 0, 10);
        List<GameProgress.ScoreEntry> entries = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String[] parts = in.getProperty("leaderboard." + i, "").split("\\|", -1);
            if (parts.length != 4) continue;
            try {
                entries.add(new GameProgress.ScoreEntry(Long.parseLong(parts[0]), parts[1],
                        Integer.parseInt(parts[2]), Integer.parseInt(parts[3])));
            } catch (NumberFormatException ignored) {}
        }
        p.replaceLeaderboard(entries);
    }

    private static GameProgress migrateLegacy() {
        GameProgress progress = new GameProgress();
        Path legacy = Path.of("purpleshift_save.properties");
        if (!Files.exists(legacy)) return progress;
        Properties old = new Properties();
        try (InputStream input = Files.newInputStream(legacy)) {
            old.load(input);
            progress.setMusicVolume(readDouble(old, "musicVolume", 0.6));
            progress.setSfxVolume(readDouble(old, "sfxVolume", 1.0));
            progress.setMusicEnabled(readBoolean(old, "musicEnabled", true));
            progress.setUnlockedLevel(readInt(old, "level", 0, 0, 9999) + 1);
            int score = readInt(old, "score", 0, 0, Integer.MAX_VALUE);
            if (score > 0) progress.putBestScore(Math.max(1, progress.unlockedLevel() - 1), score);
        } catch (IOException | RuntimeException error) {
            System.err.println("PurpleShift: legacy save migration skipped: " + error.getMessage());
        }
        return progress;
    }

    private static int readInt(Properties p, String key, int fallback, int min, int max) {
        int value = safeInt(p.getProperty(key), fallback);
        return Math.max(min, Math.min(max, value));
    }

    private static int safeInt(String text, int fallback) {
        try { return Integer.parseInt(text); }
        catch (NumberFormatException error) { return fallback; }
    }

    private static long readLong(Properties p, String key, long fallback) {
        try { return Math.max(0, Long.parseLong(p.getProperty(key, Long.toString(fallback)))); }
        catch (NumberFormatException error) { return fallback; }
    }

    private static double readDouble(Properties p, String key, double fallback) {
        try {
            double value = Double.parseDouble(p.getProperty(key, Double.toString(fallback)));
            return Double.isFinite(value) ? Math.max(0, Math.min(1, value)) : fallback;
        } catch (NumberFormatException error) { return fallback; }
    }

    private static boolean readBoolean(Properties p, String key, boolean fallback) {
        String value = p.getProperty(key);
        return value == null ? fallback : Boolean.parseBoolean(value);
    }
}
