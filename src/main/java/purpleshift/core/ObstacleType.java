package purpleshift.core;

public enum ObstacleType {
    NONE(""),
    TAPE("СКОТЧ"),
    LOCK("ЗАМОК"),
    ICE("ЛЁД"),
    DAMAGED_BOX("ПОВРЕЖДЕНО"),
    CONVEYOR_LEFT("◀"),
    CONVEYOR_RIGHT("▶");

    private final String label;

    ObstacleType(String label) { this.label = label; }
    public String label() { return label; }
    public boolean blocksSwap() { return this == LOCK || this == DAMAGED_BOX; }
    public boolean blocksGravity() { return this == DAMAGED_BOX; }
    public boolean protectsTile() { return this == TAPE || this == LOCK || this == ICE; }
    public boolean isConveyor() { return this == CONVEYOR_LEFT || this == CONVEYOR_RIGHT; }
}
