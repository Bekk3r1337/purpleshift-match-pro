package purpleshift.core;

public enum LevelModifier {
    NONE("Обычная смена"),
    PURPLE_STORM("Фиолетовый Шторм"),
    SHIFTING_CONVEYORS("Реверс конвейеров"),
    FRAGILE_CARGO("Хрупкий груз"),
    BOSS_SHIFT("Мини-босс смены"),
    NIGHT_SHIFT("Ночная смена"),
    LOCKDOWN("Аварийная блокировка"),
    STORM_SURGE("Пульсация Шторма"),
    PROCEDURAL_RIFT("Нестабильная экспедиция");

    private final String title;
    LevelModifier(String title) { this.title = title; }
    public String title() { return title; }
}
