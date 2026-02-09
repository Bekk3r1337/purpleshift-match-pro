package purpleshift.core;

public enum Perk {
    PLUS_MOVES_3("+3 хода"),
    START_BOMB("Стартовая бомба"),
    START_LINE("Стартовая линия");

    public final String title;
    Perk(String title) { this.title = title; }
}
