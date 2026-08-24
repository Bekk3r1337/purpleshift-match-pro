package purpleshift.core;

public enum TileType {
    GOFRA("Гофра", true, false),
    PURPLE_BOX("Фиолетовая коробка", true, false),
    BARCODE("Штрихкод", true, false),
    ROHLYA("Рохля", true, false),
    VEST("Жилет", true, false),
    FORM("Форма", true, false),
    PURPLE_CORE("Фиолетовое ядро", true, false),
    STORM_CRYSTAL("Кристалл Шторма", true, false),
    MIRROR_CRATE("Зеркальный груз", true, false),
    DELIVERY_CRATE("Заказ", false, false),
    LINE_HORIZONTAL("Горизонтальная линия", false, true),
    LINE_VERTICAL("Вертикальная линия", false, true),
    BOMB("Бомба", false, true),
    MEGA_CORE("Мегаядро", false, true);

    private final String displayName;
    private final boolean matchable;
    private final boolean special;

    TileType(String displayName, boolean matchable, boolean special) {
        this.displayName = displayName;
        this.matchable = matchable;
        this.special = special;
    }

    public String displayName() { return displayName; }
    public boolean isMatchable() { return matchable; }
    public boolean isSpecial() { return special; }
    public boolean isRare() { return this == STORM_CRYSTAL || this == MIRROR_CRATE; }
}
