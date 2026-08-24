package purpleshift.core;

import java.util.*;

public class AchievementManager {

    private final Map<String, Achievement> achievements = new LinkedHashMap<>();
    private final GameProgress progress;

    public AchievementManager(GameProgress progress) {
        this.progress = progress;
        add(new Achievement("FIRST_MATCH",
                "Первый матч",
                "Сделай первое совпадение"));

        add(new Achievement("ULTRA_COMBO",
                "ULTRA!",
                "Сделай комбо x2+"));

        add(new Achievement("1000_SCORE",
                "Мощный",
                "Набери 1000 очков"));

        add(new Achievement("FIRST_WIN", "Смена закрыта", "Пройди первый уровень"));
        add(new Achievement("DELIVERY_MASTER", "Мастер отгрузки", "Доставь 25 заказов"));
        add(new Achievement("BOSS_BREAKER", "Аварийная остановка", "Победи мини-босса"));
        add(new Achievement("STORM_SURVIVOR", "Глаз Шторма", "Пройди аномальную смену"));
        add(new Achievement("CAMPAIGN_COMPLETE", "Последняя смена", "Заверши кампанию"));
        add(new Achievement("PERFECT_SHIFT", "Идеальная накладная", "Получи три звезды за смену"));
        add(new Achievement("BASE_BUILDER", "Своя диспетчерская", "Улучши базу"));
        add(new Achievement("EXPEDITION", "За картой", "Заверши процедурную экспедицию"));
        add(new Achievement("ENDLESS_5000", "Сверхурочно", "Набери 5000 очков в бесконечной смене"));
        add(new Achievement("ROUTE_CHOSEN", "Собственный протокол", "Сделай сюжетный выбор"));
        add(new Achievement("ARCHIVIST", "Архивариус", "Открой все записи Бюро"));

        for (Achievement achievement : achievements.values()) {
            achievement.setUnlocked(progress.isAchievementUnlocked(achievement.getId()));
        }
    }

    private void add(Achievement a) {
        achievements.put(a.getId(), a);
    }

    public boolean unlock(String id) {
        Achievement a = achievements.get(id);
        if (a != null && !a.isUnlocked()) {
            a.unlock();
            progress.unlockAchievement(id);
            return true;
        }
        return false;
    }

    public Collection<Achievement> getAll() {
        return Collections.unmodifiableCollection(achievements.values());
    }
}
