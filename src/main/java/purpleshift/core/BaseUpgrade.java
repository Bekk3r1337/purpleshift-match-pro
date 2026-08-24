package purpleshift.core;

public enum BaseUpgrade {
    CONTROL_ROOM("Диспетчерская", "Даёт дополнительный ход в начале смены", 4, 100),
    WORKSHOP("Мастерская", "Усиливает награды бустерами", 4, 120),
    ARCHIVE("Архив Бюро", "Увеличивает награду за идеальные уровни", 3, 140),
    STORM_LAB("Лаборатория Шторма", "Усиливает комбо в аномальных сменах", 3, 180);

    private final String title;
    private final String description;
    private final int maxLevel;
    private final int baseCost;

    BaseUpgrade(String title, String description, int maxLevel, int baseCost) {
        this.title = title;
        this.description = description;
        this.maxLevel = maxLevel;
        this.baseCost = baseCost;
    }

    public String title() { return title; }
    public String description() { return description; }
    public int maxLevel() { return maxLevel; }
    public int costForLevel(int currentLevel) { return baseCost + currentLevel * baseCost / 2; }
}
