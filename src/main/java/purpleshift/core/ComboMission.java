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
    public boolean isCompleted() { return progress >= requiredCount; }

    @Override
    public String getText() {
        int p = Math.min(progress, requiredCount);
        return "Сделать COMBO " + requiredCount + " раз (x" + (requiredDepth + 1) + "+) (" + p + "/" + requiredCount + ")";
    }
}
