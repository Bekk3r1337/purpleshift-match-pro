package purpleshift.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;

public final class SaveManager {
    private static final String VERSION = "3";
    private static final String OVERRIDE_PROPERTY = "purpleshift.save.path";

    private SaveManager() {}

    public static GameProgress loadProgress() {
        Path path = savePath();
        if (Files.exists(path)) return loadRecovering(path);
        Path previous = path.resolveSibling("save-v2.properties");
        if (Files.exists(previous)) {
            GameProgress upgraded = load(previous);
            saveProgress(upgraded);
            RuntimeDiagnostics.log("Сохранение v2 перенесено в v3");
            return upgraded;
        }
        GameProgress migrated = migrateLegacy();
        saveProgress(migrated);
        return migrated;
    }

    public static void saveProgress(GameProgress progress) { save(savePath(), progress); }

    public static String exportPayload(GameProgress progress) {
        Properties properties = writeProperties(progress);
        properties.setProperty("integrity.checksum", checksum(properties));
        try {
            StringWriter output = new StringWriter();
            properties.store(output, "PurpleShift Match PRO cloud save v" + VERSION);
            return output.toString();
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    public static GameProgress importPayload(String payload) {
        if (payload == null || payload.isBlank()) throw new IllegalArgumentException("Пустое облачное сохранение");
        try {
            Properties properties = new Properties();
            properties.load(new StringReader(payload));
            verifyChecksum(properties);
            GameProgress progress = new GameProgress();
            readProperties(properties, progress);
            return progress;
        } catch (IOException error) {
            throw new IllegalArgumentException("Некорректное облачное сохранение", error);
        }
    }

    public static Path savePath() {
        String override = System.getProperty(OVERRIDE_PROPERTY);
        if (override != null && !override.isBlank()) return Path.of(override);
        return Path.of(System.getProperty("user.home"), ".purpleshift", "save-v3.properties");
    }

    static GameProgress loadRecovering(Path path) {
        try {
            return loadStrict(path);
        } catch (IOException | RuntimeException primaryError) {
            RuntimeDiagnostics.logError("Основное сохранение повреждено", primaryError);
            Path backup = path.resolveSibling(path.getFileName() + ".bak");
            if (Files.exists(backup)) {
                try {
                    GameProgress recovered = loadStrict(backup);
                    Path damaged = path.resolveSibling(path.getFileName() + ".damaged-" + System.currentTimeMillis());
                    if (Files.exists(path)) Files.move(path, damaged, StandardCopyOption.REPLACE_EXISTING);
                    Files.copy(backup, path, StandardCopyOption.REPLACE_EXISTING);
                    RuntimeDiagnostics.log("Прогресс автоматически восстановлен из резервной копии");
                    return recovered;
                } catch (IOException | RuntimeException backupError) {
                    RuntimeDiagnostics.logError("Резервная копия также повреждена", backupError);
                }
            }
            return new GameProgress();
        }
    }

    static GameProgress load(Path path) {
        try {
            return loadStrict(path);
        } catch (IOException | RuntimeException error) {
            System.err.println("PurpleShift: save could not be loaded: " + error.getMessage());
            return new GameProgress();
        }
    }

    private static GameProgress loadStrict(Path path) throws IOException {
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(path)) { properties.load(input); }
        verifyChecksum(properties);
        GameProgress progress = new GameProgress();
        readProperties(properties, progress);
        return progress;
    }

    static void save(Path path, GameProgress progress) {
        try {
            Path parent = path.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            Properties properties = writeProperties(progress);
            properties.setProperty("integrity.checksum", checksum(properties));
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
        out.setProperty("settings.animationSpeed", Double.toString(p.animationSpeed()));
        out.setProperty("settings.reducedMotion", Boolean.toString(p.reducedMotion()));
        out.setProperty("settings.screenShake", Boolean.toString(p.screenShake()));
        out.setProperty("settings.colorblind", Boolean.toString(p.colorblindMode()));
        out.setProperty("settings.highContrast", Boolean.toString(p.highContrast()));
        out.setProperty("settings.tutorialCompleted", Boolean.toString(p.tutorialCompleted()));
        out.setProperty("settings.autoHintSeconds", Integer.toString(p.autoHintSeconds()));
        out.setProperty("profile.alias", p.playerAlias());
        out.setProperty("profile.id", p.playerId());
        out.setProperty("story.ending", p.selectedEnding());
        out.setProperty("meta.supplyCredits", Integer.toString(p.supplyCredits()));
        out.setProperty("stats.endlessBest", Integer.toString(p.endlessBest()));
        out.setProperty("cosmetic.selected", p.selectedTheme().name());
        out.setProperty("cosmetic.unlocked", p.unlockedThemes().stream().map(Enum::name).sorted().reduce((a, b) -> a + "," + b).orElse("CLASSIC"));

        for (BoosterType type : BoosterType.values()) {
            out.setProperty("booster." + type.name(), Integer.toString(p.boosterCount(type)));
        }
        for (PersistentPerk perk : PersistentPerk.values()) {
            out.setProperty("perk." + perk.name(), Integer.toString(p.perkLevel(perk)));
        }
        for (BaseUpgrade upgrade : BaseUpgrade.values()) {
            out.setProperty("base." + upgrade.name(), Integer.toString(p.baseLevel(upgrade)));
        }
        for (StoryRoute route : StoryRoute.values()) {
            out.setProperty("story.route." + route.name(), Integer.toString(p.routePoints(route)));
        }
        for (var entry : p.bestScores().entrySet()) {
            out.setProperty("score.level." + entry.getKey(), Integer.toString(entry.getValue()));
        }
        for (var entry : p.bestStars().entrySet()) {
            out.setProperty("stars.level." + entry.getKey(), Integer.toString(entry.getValue()));
        }
        for (var entry : p.dailyBestScores().entrySet()) {
            out.setProperty("score.daily." + entry.getKey(), Integer.toString(entry.getValue()));
        }
        for (var entry : p.weeklyBestScores().entrySet()) {
            out.setProperty("score.weekly." + entry.getKey(), Integer.toString(entry.getValue()));
        }
        out.setProperty("achievements", String.join(",", p.unlockedAchievements()));
        out.setProperty("codex", String.join(",", p.codexEntries()));
        out.setProperty("perfect.claimed", p.claimedPerfectRewards().stream().sorted().map(String::valueOf).reduce((a, b) -> a + "," + b).orElse(""));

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
        p.setAnimationSpeed(readDoubleRange(in, "settings.animationSpeed", 1.0, 0.5, 2.5));
        p.setReducedMotion(readBoolean(in, "settings.reducedMotion", false));
        p.setScreenShake(readBoolean(in, "settings.screenShake", true));
        p.setColorblindMode(readBoolean(in, "settings.colorblind", false));
        p.setHighContrast(readBoolean(in, "settings.highContrast", false));
        p.setTutorialCompleted(readBoolean(in, "settings.tutorialCompleted", false));
        p.setAutoHintSeconds(readInt(in, "settings.autoHintSeconds", 0, 0, 30));
        p.setPlayerAlias(in.getProperty("profile.alias", "Кладовщик"));
        p.setPlayerId(in.getProperty("profile.id", ""));
        p.setSelectedEnding(in.getProperty("story.ending", ""));
        p.setSupplyCredits(readInt(in, "meta.supplyCredits", 0, 0, Integer.MAX_VALUE));
        p.setEndlessBest(readInt(in, "stats.endlessBest", 0, 0, Integer.MAX_VALUE));

        for (BoosterType type : BoosterType.values()) {
            p.setBoosterCount(type, readInt(in, "booster." + type.name(), p.boosterCount(type), 0, 999));
        }
        for (PersistentPerk perk : PersistentPerk.values()) {
            p.setPerkLevel(perk, readInt(in, "perk." + perk.name(), 0, 0, perk.maxLevel()));
        }
        for (BaseUpgrade upgrade : BaseUpgrade.values()) {
            p.setBaseLevel(upgrade, readInt(in, "base." + upgrade.name(), 0, 0, upgrade.maxLevel()));
        }
        for (StoryRoute route : StoryRoute.values()) {
            int count = readInt(in, "story.route." + route.name(), 0, 0, 99);
            for (int i = 0; i < count; i++) p.addRoutePoint(route);
        }
        Set<CosmeticTheme> themes = new HashSet<>();
        Arrays.stream(in.getProperty("cosmetic.unlocked", "CLASSIC").split(","))
                .map(String::trim).forEach(name -> { try { themes.add(CosmeticTheme.valueOf(name)); } catch (RuntimeException ignored) {} });
        p.replaceUnlockedThemes(themes);
        try { p.setSelectedTheme(CosmeticTheme.valueOf(in.getProperty("cosmetic.selected", "CLASSIC"))); }
        catch (RuntimeException ignored) {}
        for (String key : in.stringPropertyNames()) {
            if (key.startsWith("score.level.")) {
                int level = safeInt(key.substring("score.level.".length()), -1);
                int score = readInt(in, key, 0, 0, Integer.MAX_VALUE);
                p.putBestScore(level, score);
            } else if (key.startsWith("stars.level.")) {
                int level = safeInt(key.substring("stars.level.".length()), -1);
                p.putBestStars(level, readInt(in, key, 0, 0, 3));
            } else if (key.startsWith("score.daily.")) {
                String date = key.substring("score.daily.".length());
                try {
                    LocalDate.parse(date);
                    p.putDailyBest(date, readInt(in, key, 0, 0, Integer.MAX_VALUE));
                } catch (RuntimeException ignored) {}
            } else if (key.startsWith("score.weekly.")) {
                String period = key.substring("score.weekly.".length());
                if (!period.isBlank()) p.putWeeklyBest(period, readInt(in, key, 0, 0, Integer.MAX_VALUE));
            }
        }

        String achievements = in.getProperty("achievements", "");
        Set<String> unlocked = new HashSet<>();
        Arrays.stream(achievements.split(",")).map(String::trim).filter(s -> !s.isEmpty()).forEach(unlocked::add);
        p.replaceAchievements(unlocked);

        Set<String> codex = new HashSet<>();
        Arrays.stream(in.getProperty("codex", "").split(",")).map(String::trim).filter(s -> !s.isEmpty()).forEach(codex::add);
        p.replaceCodex(codex);
        Set<Integer> perfect = new HashSet<>();
        Arrays.stream(in.getProperty("perfect.claimed", "").split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(value -> safeInt(value, -1)).filter(value -> value > 0).forEach(perfect::add);
        p.replaceClaimedPerfectRewards(perfect);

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

    private static double readDoubleRange(Properties p, String key, double fallback, double min, double max) {
        try {
            double value = Double.parseDouble(p.getProperty(key, Double.toString(fallback)));
            return Double.isFinite(value) ? Math.max(min, Math.min(max, value)) : fallback;
        } catch (NumberFormatException error) { return fallback; }
    }

    private static String checksum(Properties properties) {
        TreeMap<String, String> sorted = new TreeMap<>();
        for (String key : properties.stringPropertyNames()) {
            if (!key.equals("integrity.checksum")) sorted.put(key, properties.getProperty(key, ""));
        }
        StringBuilder canonical = new StringBuilder();
        sorted.forEach((key, value) -> canonical.append(key).append('=').append(value).append('\n'));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static void verifyChecksum(Properties properties) {
        int version = safeInt(properties.getProperty("save.version"), 2);
        if (version < 3) return;
        String expected = properties.getProperty("integrity.checksum", "");
        if (expected.isBlank() || !MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                checksum(properties).getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalStateException("Нарушена целостность сохранения");
        }
    }

    private static boolean readBoolean(Properties p, String key, boolean fallback) {
        String value = p.getProperty(key);
        return value == null ? fallback : Boolean.parseBoolean(value);
    }
}
