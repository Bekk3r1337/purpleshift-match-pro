package purpleshift.core;

public enum PersistentPerk {
    EXTRA_MOVES("Запас времени", "Каждый уровень начинается с дополнительными ходами", 3, 1),
    START_SPECIAL("Аварийный комплект", "Добавляет случайную спецфишку в начале уровня", 3, 1),
    COMBO_POWER("Комбо-разряд", "Повышает множитель очков за каскады", 3, 2),
    BOOSTER_SUPPLY("Склад инструментов", "Выдаёт дополнительные бустеры за пройденную зону", 3, 2);

    private final String title;
    private final String description;
    private final int maxLevel;
    private final int baseCost;

    PersistentPerk(String title, String description, int maxLevel, int baseCost) {
        this.title = title;
        this.description = description;
        this.maxLevel = maxLevel;
        this.baseCost = baseCost;
    }

    public String title() { return title; }
    public String description() { return description; }
    public int maxLevel() { return maxLevel; }
    public int costForLevel(int currentLevel) { return baseCost + currentLevel; }
}
