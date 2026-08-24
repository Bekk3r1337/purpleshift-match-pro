package purpleshift.core;

public enum ObstacleType {
    NONE(""),
    TAPE("СКОТЧ"),
    LOCK("ЗАМОК"),
    ICE("ЛЁД"),
    DAMAGED_BOX("ПОВРЕЖДЕНО"),
    CONVEYOR_LEFT("◀"),
    CONVEYOR_RIGHT("▶"),
    PORTAL("ПОРТАЛ"),
    TAPE_GENERATOR("ГЕНЕРАТОР"),
    TRASH_COMPACTOR("КОНТЕЙНЕР"),
    UNSTABLE_CELL("НЕСТАБИЛЬНО");

    private final String label;

    ObstacleType(String label) { this.label = label; }
    public String label() { return label; }
    public boolean blocksSwap() {
        return this == LOCK || this == DAMAGED_BOX || this == TAPE_GENERATOR || this == TRASH_COMPACTOR;
    }
    public boolean blocksGravity() {
        return this == DAMAGED_BOX || this == TAPE_GENERATOR || this == TRASH_COMPACTOR;
    }
    public boolean protectsTile() { return this == TAPE || this == LOCK || this == ICE; }
    public boolean isConveyor() { return this == CONVEYOR_LEFT || this == CONVEYOR_RIGHT; }
    public boolean isFloorEffect() { return isConveyor() || this == PORTAL || this == UNSTABLE_CELL; }
    public boolean isDamageable() { return this != NONE && !isFloorEffect(); }

    public String description() {
        return switch (this) {
            case NONE -> "";
            case TAPE -> "Снимается совпадением на клетке";
            case LOCK -> "Запрещает перестановку, пока не будет разбит";
            case ICE -> "Имеет несколько защитных слоёв";
            case DAMAGED_BOX -> "Блокирует падение и разрушается рядом со взрывом";
            case CONVEYOR_LEFT, CONVEYOR_RIGHT -> "Сдвигает ряд после хода";
            case PORTAL -> "Меняет местами грузы между связанными клетками";
            case TAPE_GENERATOR -> "Регулярно затягивает соседнюю клетку скотчем";
            case TRASH_COMPACTOR -> "Прочная блокировка в три слоя";
            case UNSTABLE_CELL -> "Периодически меняет лежащую на ней фишку";
        };
    }
}
