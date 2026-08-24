package purpleshift.core;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class GameProgress {
    public record ScoreEntry(long epochSecond, String mode, int level, int score) {}

    private int unlockedLevel = 1;
    private int perkTokens;
    private final Map<Integer, Integer> bestScores = new HashMap<>();
    private final Map<Integer, Integer> bestStars = new HashMap<>();
    private final Map<String, Integer> dailyBestScores = new HashMap<>();
    private final Map<String, Integer> weeklyBestScores = new HashMap<>();
    private final EnumMap<BoosterType, Integer> boosters = new EnumMap<>(BoosterType.class);
    private final EnumMap<PersistentPerk, Integer> perkLevels = new EnumMap<>(PersistentPerk.class);
    private final EnumMap<BaseUpgrade, Integer> baseLevels = new EnumMap<>(BaseUpgrade.class);
    private final EnumMap<StoryRoute, Integer> routePoints = new EnumMap<>(StoryRoute.class);
    private final Set<String> unlockedAchievements = new HashSet<>();
    private final Set<String> codexEntries = new HashSet<>();
    private final Set<Integer> claimedPerfectRewards = new HashSet<>();
    private final Set<CosmeticTheme> unlockedThemes = new HashSet<>();
    private final List<ScoreEntry> leaderboard = new ArrayList<>();

    private double musicVolume = 0.6;
    private double sfxVolume = 1.0;
    private boolean musicEnabled = true;
    private boolean fullscreen = true;
    private double animationSpeed = 1.0;
    private boolean reducedMotion;
    private boolean screenShake = true;
    private boolean colorblindMode;
    private boolean highContrast;
    private boolean tutorialCompleted;
    private int autoHintSeconds;

    private int supplyCredits;
    private int endlessBest;
    private int perfectLevels;
    private CosmeticTheme selectedTheme = CosmeticTheme.CLASSIC;
    private String playerAlias = "Кладовщик";
    private String playerId = UUID.randomUUID().toString();
    private String selectedEnding = "";

    private int gamesPlayed;
    private int gamesWon;
    private int gamesLost;
    private int currentWinStreak;
    private int bestWinStreak;
    private long totalScore;
    private long tilesRemoved;
    private int deliveries;
    private int bossesDefeated;

    public GameProgress() {
        boosters.put(BoosterType.HAMMER, 3);
        boosters.put(BoosterType.SHUFFLE, 2);
        boosters.put(BoosterType.EXTRA_MOVES, 2);
        for (PersistentPerk perk : PersistentPerk.values()) perkLevels.put(perk, 0);
        for (BaseUpgrade upgrade : BaseUpgrade.values()) baseLevels.put(upgrade, 0);
        for (StoryRoute route : StoryRoute.values()) routePoints.put(route, 0);
        unlockedThemes.add(CosmeticTheme.CLASSIC);
    }

    public int unlockedLevel() { return unlockedLevel; }
    public void setUnlockedLevel(int value) { unlockedLevel = Math.max(1, value); }
    public boolean isLevelUnlocked(int levelNumber) { return levelNumber <= unlockedLevel; }
    public int bestScore(int levelNumber) { return bestScores.getOrDefault(levelNumber, 0); }
    public Map<Integer, Integer> bestScores() { return Collections.unmodifiableMap(bestScores); }
    public int bestStars(int levelNumber) { return bestStars.getOrDefault(levelNumber, 0); }
    public Map<Integer, Integer> bestStars() { return Collections.unmodifiableMap(bestStars); }

    public void recordGameStarted() { gamesPlayed++; }

    public void recordVictory(int levelNumber, int score, int removed, int delivered, boolean boss, boolean daily) {
        recordVictory(levelNumber, score, removed, delivered, boss, daily, 1);
    }

    public void recordVictory(int levelNumber, int score, int removed, int delivered, boolean boss, boolean daily, int stars) {
        gamesWon++;
        currentWinStreak++;
        bestWinStreak = Math.max(bestWinStreak, currentWinStreak);
        totalScore += Math.max(0, score);
        tilesRemoved += Math.max(0, removed);
        deliveries += Math.max(0, delivered);
        if (boss) bossesDefeated++;
        perkTokens++;
        if (!daily) {
            unlockedLevel = Math.max(unlockedLevel, levelNumber + 1);
            bestScores.merge(levelNumber, score, Math::max);
            int earnedStars = Math.max(1, Math.min(3, stars));
            bestStars.merge(levelNumber, earnedStars, Math::max);
            supplyCredits += earnedStars * 25 + (boss ? 50 : 0);
            if (earnedStars == 3 && claimedPerfectRewards.add(levelNumber)) {
                perfectLevels++;
                int archiveBonus = baseLevel(BaseUpgrade.ARCHIVE);
                supplyCredits += 75 + archiveBonus * 25;
                grantBooster(BoosterType.HAMMER, 1 + (archiveBonus >= 2 ? 1 : 0));
                codexEntries.add(CodexEntry.PERFECT_MANIFEST.name());
            }
        } else {
            dailyBestScores.merge(LocalDate.now().toString(), score, Math::max);
            supplyCredits += 30;
        }
        addScore(new ScoreEntry(System.currentTimeMillis() / 1000, daily ? "Ежедневная" : "Кампания", levelNumber, score));
    }

    public void recordLoss(int score, int removed, int delivered) {
        gamesLost++;
        currentWinStreak = 0;
        totalScore += Math.max(0, score);
        tilesRemoved += Math.max(0, removed);
        deliveries += Math.max(0, delivered);
    }

    public void recordChallenge(GameMode mode, String periodKey, int level, int score,
                                int removed, int delivered, boolean completed) {
        if (completed) {
            gamesWon++;
            currentWinStreak++;
            bestWinStreak = Math.max(bestWinStreak, currentWinStreak);
            supplyCredits += mode == GameMode.EXPEDITION ? 60 : 40;
        } else {
            gamesLost++;
            currentWinStreak = 0;
        }
        totalScore += Math.max(0, score);
        tilesRemoved += Math.max(0, removed);
        deliveries += Math.max(0, delivered);
        if (mode == GameMode.WEEKLY && periodKey != null) weeklyBestScores.merge(periodKey, score, Math::max);
        if (mode == GameMode.ENDLESS) endlessBest = Math.max(endlessBest, score);
        addScore(new ScoreEntry(System.currentTimeMillis() / 1000, mode.title(), level, score));
    }

    private void addScore(ScoreEntry entry) {
        leaderboard.add(entry);
        leaderboard.sort((a, b) -> Integer.compare(b.score(), a.score()));
        if (leaderboard.size() > 10) leaderboard.subList(10, leaderboard.size()).clear();
    }

    public List<ScoreEntry> leaderboard() { return List.copyOf(leaderboard); }
    public void replaceLeaderboard(List<ScoreEntry> entries) {
        leaderboard.clear();
        leaderboard.addAll(entries.stream().limit(10).toList());
    }
    public int dailyBest(String date) { return dailyBestScores.getOrDefault(date, 0); }
    public Map<String, Integer> dailyBestScores() { return Collections.unmodifiableMap(dailyBestScores); }
    public int weeklyBest(String key) { return weeklyBestScores.getOrDefault(key, 0); }
    public Map<String, Integer> weeklyBestScores() { return Collections.unmodifiableMap(weeklyBestScores); }
    public int endlessBest() { return endlessBest; }

    public int boosterCount(BoosterType type) { return boosters.getOrDefault(type, 0); }
    public void setBoosterCount(BoosterType type, int count) { boosters.put(type, Math.max(0, count)); }
    public boolean useBooster(BoosterType type) {
        int count = boosterCount(type);
        if (count <= 0) return false;
        boosters.put(type, count - 1);
        return true;
    }
    public void grantBooster(BoosterType type, int amount) { setBoosterCount(type, boosterCount(type) + amount); }

    public int perkTokens() { return perkTokens; }
    public void setPerkTokens(int value) { perkTokens = Math.max(0, value); }
    public int perkLevel(PersistentPerk perk) { return perkLevels.getOrDefault(perk, 0); }
    public void setPerkLevel(PersistentPerk perk, int level) {
        perkLevels.put(perk, Math.max(0, Math.min(perk.maxLevel(), level)));
    }
    public boolean purchasePerk(PersistentPerk perk) {
        int current = perkLevel(perk);
        if (current >= perk.maxLevel()) return false;
        int cost = perk.costForLevel(current);
        if (perkTokens < cost) return false;
        perkTokens -= cost;
        perkLevels.put(perk, current + 1);
        return true;
    }

    public boolean isAchievementUnlocked(String id) { return unlockedAchievements.contains(id); }
    public void unlockAchievement(String id) { unlockedAchievements.add(id); }
    public Set<String> unlockedAchievements() { return Collections.unmodifiableSet(unlockedAchievements); }
    public void replaceAchievements(Set<String> ids) {
        unlockedAchievements.clear();
        unlockedAchievements.addAll(ids);
    }

    public double musicVolume() { return musicVolume; }
    public void setMusicVolume(double value) { musicVolume = clampVolume(value); }
    public double sfxVolume() { return sfxVolume; }
    public void setSfxVolume(double value) { sfxVolume = clampVolume(value); }
    public boolean musicEnabled() { return musicEnabled; }
    public void setMusicEnabled(boolean value) { musicEnabled = value; }
    public boolean fullscreen() { return fullscreen; }
    public void setFullscreen(boolean value) { fullscreen = value; }
    public double animationSpeed() { return animationSpeed; }
    public void setAnimationSpeed(double value) {
        if (Double.isFinite(value)) animationSpeed = Math.max(0.5, Math.min(2.5, value));
    }
    public boolean reducedMotion() { return reducedMotion; }
    public void setReducedMotion(boolean value) { reducedMotion = value; }
    public boolean screenShake() { return screenShake; }
    public void setScreenShake(boolean value) { screenShake = value; }
    public boolean colorblindMode() { return colorblindMode; }
    public void setColorblindMode(boolean value) { colorblindMode = value; }
    public boolean highContrast() { return highContrast; }
    public void setHighContrast(boolean value) { highContrast = value; }
    public boolean tutorialCompleted() { return tutorialCompleted; }
    public void setTutorialCompleted(boolean value) { tutorialCompleted = value; }
    public int autoHintSeconds() { return autoHintSeconds; }
    public void setAutoHintSeconds(int value) { autoHintSeconds = Math.max(0, Math.min(30, value)); }

    private static double clampVolume(double value) {
        if (!Double.isFinite(value)) return 0.6;
        return Math.max(0, Math.min(1, value));
    }

    public int gamesPlayed() { return gamesPlayed; }
    public int gamesWon() { return gamesWon; }
    public int gamesLost() { return gamesLost; }
    public int currentWinStreak() { return currentWinStreak; }
    public int bestWinStreak() { return bestWinStreak; }
    public long totalScore() { return totalScore; }
    public long tilesRemoved() { return tilesRemoved; }
    public int deliveries() { return deliveries; }
    public int bossesDefeated() { return bossesDefeated; }
    public int perfectLevels() { return perfectLevels; }

    public int supplyCredits() { return supplyCredits; }
    public void setSupplyCredits(int value) { supplyCredits = Math.max(0, value); }
    public int baseLevel(BaseUpgrade upgrade) { return baseLevels.getOrDefault(upgrade, 0); }
    public void setBaseLevel(BaseUpgrade upgrade, int value) {
        baseLevels.put(upgrade, Math.max(0, Math.min(upgrade.maxLevel(), value)));
    }
    public boolean purchaseBaseUpgrade(BaseUpgrade upgrade) {
        int level = baseLevel(upgrade);
        if (level >= upgrade.maxLevel()) return false;
        int cost = upgrade.costForLevel(level);
        if (supplyCredits < cost) return false;
        supplyCredits -= cost;
        baseLevels.put(upgrade, level + 1);
        if (upgrade == BaseUpgrade.WORKSHOP) grantBooster(BoosterType.SHUFFLE, 1);
        return true;
    }

    public void addRoutePoint(StoryRoute route) {
        if (route != null && route != StoryRoute.UNDECIDED) routePoints.merge(route, 1, Integer::sum);
    }
    public int routePoints(StoryRoute route) { return routePoints.getOrDefault(route, 0); }
    public StoryRoute dominantRoute() {
        return routePoints.entrySet().stream().filter(e -> e.getKey() != StoryRoute.UNDECIDED && e.getValue() > 0)
                .max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(StoryRoute.UNDECIDED);
    }

    public void unlockCodex(CodexEntry entry) { if (entry != null) codexEntries.add(entry.name()); }
    public boolean hasCodex(CodexEntry entry) { return codexEntries.contains(entry.name()); }
    public Set<String> codexEntries() { return Collections.unmodifiableSet(codexEntries); }
    public void replaceCodex(Set<String> ids) { codexEntries.clear(); codexEntries.addAll(ids); }
    public Set<Integer> claimedPerfectRewards() { return Collections.unmodifiableSet(claimedPerfectRewards); }
    public void replaceClaimedPerfectRewards(Set<Integer> ids) {
        claimedPerfectRewards.clear(); claimedPerfectRewards.addAll(ids); perfectLevels = ids.size();
    }

    public CosmeticTheme selectedTheme() { return selectedTheme; }
    public void setSelectedTheme(CosmeticTheme theme) {
        if (theme != null && unlockedThemes.contains(theme)) selectedTheme = theme;
    }
    public boolean isThemeUnlocked(CosmeticTheme theme) { return unlockedThemes.contains(theme); }
    public Set<CosmeticTheme> unlockedThemes() { return Collections.unmodifiableSet(unlockedThemes); }
    public void replaceUnlockedThemes(Set<CosmeticTheme> themes) {
        unlockedThemes.clear(); unlockedThemes.add(CosmeticTheme.CLASSIC); unlockedThemes.addAll(themes);
        if (!unlockedThemes.contains(selectedTheme)) selectedTheme = CosmeticTheme.CLASSIC;
    }
    public boolean unlockTheme(CosmeticTheme theme) {
        if (theme == null || unlockedThemes.contains(theme) || supplyCredits < theme.cost()) return false;
        supplyCredits -= theme.cost(); unlockedThemes.add(theme); return true;
    }

    public String playerAlias() { return playerAlias; }
    public void setPlayerAlias(String value) {
        if (value != null && !value.isBlank()) playerAlias = value.strip().substring(0, Math.min(24, value.strip().length()));
    }
    public String playerId() { return playerId; }
    void setPlayerId(String value) {
        try { playerId = UUID.fromString(value).toString(); } catch (RuntimeException ignored) {}
    }
    public String selectedEnding() { return selectedEnding; }
    public void setSelectedEnding(String value) { selectedEnding = value == null ? "" : value; }

    void setStats(int played, int won, int lost, int streak, int bestStreak,
                  long score, long removed, int delivered, int bosses) {
        gamesPlayed = Math.max(0, played);
        gamesWon = Math.max(0, won);
        gamesLost = Math.max(0, lost);
        currentWinStreak = Math.max(0, streak);
        bestWinStreak = Math.max(currentWinStreak, bestStreak);
        totalScore = Math.max(0, score);
        tilesRemoved = Math.max(0, removed);
        deliveries = Math.max(0, delivered);
        bossesDefeated = Math.max(0, bosses);
    }

    void putBestScore(int level, int score) { if (level > 0 && score >= 0) bestScores.put(level, score); }
    void putBestStars(int level, int stars) { if (level > 0) bestStars.put(level, Math.max(0, Math.min(3, stars))); }
    void putDailyBest(String date, int score) { if (date != null && score >= 0) dailyBestScores.put(date, score); }
    void putWeeklyBest(String key, int score) { if (key != null && score >= 0) weeklyBestScores.put(key, score); }
    void setEndlessBest(int value) { endlessBest = Math.max(0, value); }
}
