package purpleshift.core;

import java.util.*;

public class AchievementManager {

    private final Map<String, Achievement> achievements = new HashMap<>();

    public AchievementManager() {
        add(new Achievement("FIRST_MATCH",
                "Первый матч",
                "Сделай первое совпадение"));

        add(new Achievement("ULTRA_COMBO",
                "ULTRA!",
                "Сделай комбо x2+"));

        add(new Achievement("1000_SCORE",
                "Мощный",
                "Набери 1000 очков"));
    }

    private void add(Achievement a) {
        achievements.put(a.getId(), a);
    }

    public void unlock(String id) {
        Achievement a = achievements.get(id);
        if (a != null && !a.isUnlocked()) {
            a.unlock();
            System.out.println("🏆 Achievement unlocked: " + a.getTitle());
        }
    }

    public Collection<Achievement> getAll() {
        return achievements.values();
    }
}
