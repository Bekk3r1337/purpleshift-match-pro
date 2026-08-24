package purpleshift.core;

public enum CosmeticTheme {
    CLASSIC("Классическая смена", "#ff70ff", "#6f2af0", 0),
    NIGHT_SHIFT("Ночная отгрузка", "#65d8ff", "#203a86", 250),
    AMBER_WAREHOUSE("Янтарный склад", "#ffc857", "#9d4e16", 350),
    STORM_CORE("Сердце Шторма", "#e98cff", "#8c12b8", 500);

    private final String title;
    private final String accent;
    private final String dark;
    private final int cost;

    CosmeticTheme(String title, String accent, String dark, int cost) {
        this.title = title;
        this.accent = accent;
        this.dark = dark;
        this.cost = cost;
    }

    public String title() { return title; }
    public String accent() { return accent; }
    public String dark() { return dark; }
    public int cost() { return cost; }
}
