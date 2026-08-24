package purpleshift.core;

public enum StoryRoute {
    UNDECIDED("Путь не выбран"),
    ORDER("Порядок", "Сохранить склад и подчинить аномалию"),
    STORM("Шторм", "Принять силу разлома"),
    PEOPLE("Смена", "Защитить людей, даже нарушив протокол");

    private final String title;
    private final String description;

    StoryRoute(String title) { this(title, ""); }
    StoryRoute(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String title() { return title; }
    public String description() { return description; }
}
