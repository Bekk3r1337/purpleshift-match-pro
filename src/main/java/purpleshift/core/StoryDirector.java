package purpleshift.core;

import java.util.List;

public final class StoryDirector {
    public record Dialogue(String speaker, String text) {}

    private StoryDirector() {}

    public static boolean hasChoiceAfter(int level) {
        return level == 35 || level == 45 || level == 55;
    }

    public static List<Dialogue> briefingFor(LevelDefinition level) {
        if (level.number() == 31) return List.of(
                new Dialogue("Мира", "Архив открыл маршрут в смены, которых не было."),
                new Dialogue("Диспетчер", "Не покидайте утверждённую зону."));
        if (level.number() == 41) return List.of(
                new Dialogue("Рэй", "В зеркальном складе есть наши копии. Не верь одинаковым накладным."));
        if (level.number() == 51) return List.of(
                new Dialogue("Диспетчер Ноль", "Ты уже сделал выбор. Осталось понять, чей."));
        if (level.number() == 60) return List.of(
                new Dialogue("Фиолетовый Шторм", "Последняя смена существует только пока ты её продолжаешь."));
        return List.of();
    }

    public static String ending(GameProgress progress) {
        StoryRoute route = progress.dominantRoute();
        return switch (route) {
            case ORDER -> "ФИНАЛ: ПРОТОКОЛ СОХРАНЁН\nТы запечатал разлом и стал новым смотрителем комплекса. Шторм затих, но терминал продолжил печатать накладные.";
            case STORM -> "ФИНАЛ: ПО ТУ СТОРОНУ СМЕНЫ\nТы вошёл в Сердце Шторма и научился менять маршруты складов. Теперь каждая аномальная смена начинается с твоего сигнала.";
            case PEOPLE -> "ФИНАЛ: СМЕНА ЖИВА\nТы отключил протокол и вывел сотрудников из комплекса. Склад исчез, но вся команда помнит путь обратно.";
            case UNDECIDED -> "ФИНАЛ: ОТКРЫТАЯ НАКЛАДНАЯ\nТы не отдал склад ни одной из сторон. Разлом остался открытым для новых экспедиций.";
        };
    }
}
