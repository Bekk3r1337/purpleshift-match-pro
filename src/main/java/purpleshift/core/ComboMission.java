package purpleshift.core;

public class ComboMission implements Mission {
    private final int requiredDepth; // например 2 = ультра-комбо (depth>=2)
    private final int requiredCount;
    private int progress = 0;

    public ComboMission(int requiredDepth, int requiredCount) {
        this.requiredDepth = requiredDepth;
        this.requiredCount = requiredCount;
    }

    @Override
    public void onCombo(int depth) {
        if (depth >= requiredDepth) progress++;
    }

    @Override
    public int progress() { return progress; }

    @Override
    public int required() { return requiredCount; }

    @Override
    public String objective() { return "Каскад x" + (requiredDepth + 1) + "+"; }
}
