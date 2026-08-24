package purpleshift.core;

public final class ScoreRating {
    private ScoreRating() {}

    public static int twoStarScore(LevelDefinition level) {
        return 450 + Math.min(level.number(), 60) * 32;
    }

    public static int threeStarScore(LevelDefinition level) {
        return twoStarScore(level) + 500;
    }

    public static int stars(LevelDefinition level, int score, boolean completed) {
        if (!completed) return 0;
        if (score >= threeStarScore(level)) return 3;
        if (score >= twoStarScore(level)) return 2;
        return 1;
    }
}
