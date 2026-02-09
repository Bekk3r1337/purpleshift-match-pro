package purpleshift.core;

public class CreateSpecialMission implements Mission {
    private final TileType special;
    private final int required;
    private int progress = 0;

    public CreateSpecialMission(TileType special, int required) {
        this.special = special;
        this.required = required;
    }

    @Override
    public void onSpecialCreated(TileType specialType) {
        if (specialType == special) progress++;
    }

    @Override
    public boolean isCompleted() { return progress >= required; }

    @Override
    public String getText() {
        int p = Math.min(progress, required);
        return "Создать " + required + " " + special + " (" + p + "/" + required + ")";
    }
}
