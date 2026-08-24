package purpleshift.core;

public enum GameMode {
    CAMPAIGN("Кампания"),
    DAILY("Ежедневная"),
    WEEKLY("Недельная"),
    SEASONAL("Сезонное событие"),
    ENDLESS("Бесконечная смена"),
    EXPEDITION("Экспедиция"),
    CUSTOM("Пользовательский уровень");

    private final String title;

    GameMode(String title) { this.title = title; }
    public String title() { return title; }
}
