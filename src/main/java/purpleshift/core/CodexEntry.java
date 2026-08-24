package purpleshift.core;

public enum CodexEntry {
    FIRST_CORE("Первое ядро", "Образец реагирует на совпадения и накапливает энергию каскадов."),
    INFECTED_SCANNER("Заражённый сканер", "Устройство читало накладные из ещё не наступивших смен."),
    LIVING_CONVEYOR("Живая лента", "Конвейеры способны менять маршрут без команды диспетчера."),
    FROZEN_TIME("Застывшее время", "В аномальном секторе таймеры расходятся с обычным временем."),
    MIRROR_WAREHOUSE("Склад Зеркал", "Копия комплекса, где каждая ошибка порождает новый маршрут."),
    DISPATCHER("Диспетчер Ноль", "Источник приказов, появившийся раньше самого терминала."),
    STORM_HEART("Сердце Шторма", "Разлом оказался не явлением, а способом связи."),
    OUTSIDE_SHIFT("За пределами смены", "Существуют склады, которых нет ни на одной карте."),
    PERFECT_MANIFEST("Идеальная накладная", "Три звезды подтверждают полностью закрытую смену."),
    EXPEDITION_LOG("Журнал экспедиции", "Маршрут разлома меняется вместе с календарной неделей.");

    private final String title;
    private final String description;

    CodexEntry(String title, String description) {
        this.title = title;
        this.description = description;
    }

    public String title() { return title; }
    public String description() { return description; }
}
