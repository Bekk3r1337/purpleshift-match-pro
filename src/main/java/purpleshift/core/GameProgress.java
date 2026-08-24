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

public final class GameProgress {
    public record ScoreEntry(long epochSecond, String mode, int level, int score) {}

    private int unlockedLevel = 1;
    private int perkTokens;
    private final Map<Integer, Integer> bestScores = new HashMap<>();
    private final Map<String, Integer> dailyBestScores = new HashMap<>();
    private final EnumMap<BoosterType, Integer> boosters = new EnumMap<>(BoosterType.class);
    private final EnumMap<PersistentPerk, Integer> perkLevels = new EnumMap<>(PersistentPerk.class);
    private final Set<String> unlockedAchievements = new HashSet<>();
    private final List<ScoreEntry> leaderboard = new ArrayList<>();

    private double musicVolume = 0.6;
    private double sfxVolume = 1.0;
    private boolean musicEnabled = true;
    private boolean fullscreen = true;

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
    }

    public int unlockedLevel() { return unlockedLevel; }
    public void setUnlockedLevel(int value) { unlockedLevel = Math.max(1, value); }
    public boolean isLevelUnlocked(int levelNumber) { return levelNumber <= unlockedLevel; }
    public int bestScore(int levelNumber) { return bestScores.getOrDefault(levelNumber, 0); }
    public Map<Integer, Integer> bestScores() { return Collections.unmodifiableMap(bestScores); }

    public void recordGameStarted() { gamesPlayed++; }

    public void recordVictory(int levelNumber, int score, int removed, int delivered, boolean boss, boolean daily) {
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
        } else {
            dailyBestScores.merge(LocalDate.now().toString(), score, Math::max);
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
    void putDailyBest(String date, int score) { if (date != null && score >= 0) dailyBestScores.put(date, score); }
}
