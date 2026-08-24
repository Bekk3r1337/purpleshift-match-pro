package purpleshift.core;

public enum BoosterType {
    HAMMER("Молоток"),
    SHUFFLE("Перемешивание"),
    EXTRA_MOVES("+3 хода");

    private final String title;
    BoosterType(String title) { this.title = title; }
    public String title() { return title; }
}
