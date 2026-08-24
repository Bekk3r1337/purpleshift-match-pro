package purpleshift.core;

public final class ScoreMission implements Mission {
    private final int required;
    private int progress;

    public ScoreMission(int required) { this.required = required; }
    @Override public void onScoreChanged(int score) { progress = Math.max(progress, score); }
    @Override public int progress() { return progress; }
    @Override public int required() { return required; }
    @Override public String objective() { return "Набрать очки"; }
}
