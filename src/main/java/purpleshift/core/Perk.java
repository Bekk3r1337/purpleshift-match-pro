package purpleshift.core;

public enum Perk {
    PLUS_MOVES_3("+3 хода"),
    START_BOMB("Стартовая бомба"),
    START_LINE("Стартовая линия"),
    START_MEGA("Стартовое мегаядро"),
    HAMMER_REFILL("+1 молоток");

    public final String title;
    Perk(String title) { this.title = title; }
}
