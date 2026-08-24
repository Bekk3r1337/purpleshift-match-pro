package purpleshift.core;

import java.util.ArrayList;
import java.util.List;

import static purpleshift.core.MissionSpec.*;

public final class CampaignFactory {
    private CampaignFactory() {}

    public static List<LevelDefinition> createCampaign() {
        List<LevelDefinition> levels = new ArrayList<>();

        levels.add(level(1, "Первая приёмка", "Приёмка", 22,
                "Начало обычной смены. Освой поле и собери первые позиции.",
                "Терминал оживает. На экране появляется первая накладная.",
                List.of(remove(TileType.GOFRA, 12), remove(TileType.BARCODE, 10)), List.of(), 0, LevelModifier.NONE));
        levels.add(level(2, "Фиолетовая накладная", "Приёмка", 21,
                "Собери фиолетовые коробки и создай линейный заряд.",
                "Одна из коробок помечена знаком, которого нет в каталоге.",
                List.of(remove(TileType.PURPLE_BOX, 16), special(TileType.LINE_HORIZONTAL, 1)), List.of(), 0, LevelModifier.NONE));
        levels.add(level(3, "Скотч и маркировка", "Приёмка", 22,
                "Сними упаковочный скотч совпадениями.",
                "Лента затянута слишком туго, словно удерживает что-то внутри.",
                List.of(obstacle(ObstacleType.TAPE, 8), score(700)), plans(ObstacleType.TAPE, 8, 1), 0, LevelModifier.NONE));
        levels.add(level(4, "Срочные заказы", "Приёмка", 24,
                "Спусти заказы к нижнему краю поля.",
                "Терминал требует немедленной отправки трёх неизвестных посылок.",
                List.of(delivery(3), remove(TileType.FORM, 12)), List.of(), 3, LevelModifier.NONE));
        levels.add(level(5, "Сбой сканера", "Приёмка", 21,
                "Выведи из строя заражённый сканер серией совпадений.",
                "Сканер читает штрихкоды, которых физически нет на коробках.",
                List.of(boss("Заражённый сканер", 55), combo(1, 2)), plans(ObstacleType.TAPE, 6, 1), 0, LevelModifier.BOSS_SHIFT));

        levels.add(level(6, "Линия предсорта", "Предсорт", 20,
                "Запусти конвейер и удержи поток.",
                "Лента двигается сама. Диспетчерская отрицает запуск.",
                List.of(score(900), remove(TileType.ROHLYA, 14)), plans(ObstacleType.CONVEYOR_RIGHT, 8, 1), 0, LevelModifier.NONE));
        levels.add(level(7, "Ледяная лента", "Предсорт", 23,
                "Разбей двухслойный лёд.",
                "Температура падает, хотя холодильных камер поблизости нет.",
                List.of(obstacle(ObstacleType.ICE, 7), special(TileType.BOMB, 1)), plans(ObstacleType.ICE, 7, 2), 0, LevelModifier.NONE));
        levels.add(level(8, "Поток в обе стороны", "Предсорт", 22,
                "Работай с двумя встречными конвейерами.",
                "Маршруты посылок переписаны прямо во время смены.",
                List.of(delivery(2), score(1000)), concat(plans(ObstacleType.CONVEYOR_LEFT, 6, 1), plans(ObstacleType.CONVEYOR_RIGHT, 6, 1)), 2, LevelModifier.NONE));
        levels.add(level(9, "Реверс", "Предсорт", 21,
                "Конвейеры меняют направление после каждого хода.",
                "Система пытается вернуть груз туда, откуда он прибыл.",
                List.of(remove(TileType.VEST, 18), combo(1, 2)), plans(ObstacleType.CONVEYOR_RIGHT, 16, 1), 0, LevelModifier.SHIFTING_CONVEYORS));
        levels.add(level(10, "Сортировщик-13", "Предсорт", 22,
                "Останови аварийного робота-сортировщика.",
                "Манипулятор выбирает не коробки, а сотрудников.",
                List.of(boss("Сортировщик-13", 75), special(TileType.BOMB, 2)), plans(ObstacleType.LOCK, 6, 1), 0, LevelModifier.BOSS_SHIFT));

        levels.add(level(11, "Подъём на мезонин", "Мезонин", 21,
                "Открой запертые ячейки.",
                "Замки закрылись одновременно на всех этажах.",
                List.of(obstacle(ObstacleType.LOCK, 8), remove(TileType.BARCODE, 16)), plans(ObstacleType.LOCK, 8, 1), 0, LevelModifier.NONE));
        levels.add(level(12, "Повреждённый ряд", "Мезонин", 24,
                "Разбери коробки, блокирующие падение груза.",
                "За стеной из коробок слышен равномерный стук.",
                List.of(obstacle(ObstacleType.DAMAGED_BOX, 6), delivery(2)), plans(ObstacleType.DAMAGED_BOX, 6, 2), 2, LevelModifier.FRAGILE_CARGO));
        levels.add(level(13, "Высотный заказ", "Мезонин", 23,
                "Проведи четыре заказа через заблокированные секции.",
                "У каждого заказа один адрес: сектор, которого нет на карте.",
                List.of(delivery(4), score(1200)), plans(ObstacleType.DAMAGED_BOX, 5, 1), 4, LevelModifier.NONE));
        levels.add(level(14, "Запертый холод", "Мезонин", 22,
                "Сочетай замки и лёд, создавая спецфишки.",
                "Иней складывается в символ Фиолетового Шторма.",
                List.of(obstacle(ObstacleType.ICE, 6), obstacle(ObstacleType.LOCK, 6), special(TileType.LINE_VERTICAL, 2)),
                concat(plans(ObstacleType.ICE, 6, 2), plans(ObstacleType.LOCK, 6, 1)), 0, LevelModifier.NONE));
        levels.add(level(15, "Смотритель ячеек", "Мезонин", 23,
                "Победи систему блокировки мезонина.",
                "Голос из терминала называет твой табельный номер.",
                List.of(boss("Смотритель ячеек", 95), combo(2, 1)), concat(plans(ObstacleType.LOCK, 6, 1), plans(ObstacleType.ICE, 5, 2)), 0, LevelModifier.BOSS_SHIFT));

        levels.add(level(16, "Ночная отгрузка", "Отгрузка", 21,
                "Подготовь крупную партию до закрытия ворот.",
                "За воротами нет машины, но система требует отгрузку.",
                List.of(delivery(4), remove(TileType.PURPLE_BOX, 20)), plans(ObstacleType.CONVEYOR_LEFT, 8, 1), 4, LevelModifier.NONE));
        levels.add(level(17, "Хрупкая партия", "Отгрузка", 24,
                "Очисти повреждённый груз и сохрани темп.",
                "Коробки деформируются, когда на них никто не смотрит.",
                List.of(obstacle(ObstacleType.DAMAGED_BOX, 8), score(1500)), plans(ObstacleType.DAMAGED_BOX, 8, 2), 0, LevelModifier.FRAGILE_CARGO));
        levels.add(level(18, "Две линии", "Отгрузка", 20,
                "Создавай линии и запускай каскады.",
                "Маршрут погрузки складывается в повторяющийся узор.",
                List.of(special(TileType.LINE_HORIZONTAL, 2), special(TileType.LINE_VERTICAL, 2), combo(2, 1)), List.of(), 0, LevelModifier.NONE));
        levels.add(level(19, "Закрытие ворот", "Отгрузка", 23,
                "Разблокируй путь срочным заказам.",
                "Ворота закрываются раньше таймера. Кто-то управляет ими вручную.",
                List.of(delivery(3), obstacle(ObstacleType.LOCK, 8)), concat(plans(ObstacleType.LOCK, 8, 1), plans(ObstacleType.CONVEYOR_RIGHT, 8, 1)), 3, LevelModifier.SHIFTING_CONVEYORS));
        levels.add(level(20, "Погрузчик без водителя", "Отгрузка", 22,
                "Останови автономный погрузчик.",
                "Рохля движется по складу и собирает фиолетовые коробки.",
                List.of(boss("Погрузчик без водителя", 115), remove(TileType.ROHLYA, 18)), plans(ObstacleType.DAMAGED_BOX, 6, 2), 0, LevelModifier.BOSS_SHIFT));

        levels.add(level(21, "Первый разлом", "Аномальный сектор", 22,
                "Собирай появляющиеся фиолетовые ядра.",
                "Стена склада расходится, открывая помещение без номера.",
                List.of(remove(TileType.PURPLE_CORE, 12), score(1600)), plans(ObstacleType.ICE, 6, 2), 0, LevelModifier.PURPLE_STORM));
        levels.add(level(22, "Застывшая смена", "Аномальный сектор", 24,
                "Разрушь аномальный лёд и спусти образцы.",
                "Часы остановились, но счётчик ходов продолжает уменьшаться.",
                List.of(obstacle(ObstacleType.ICE, 10), delivery(3)), plans(ObstacleType.ICE, 10, 2), 3, LevelModifier.PURPLE_STORM));
        levels.add(level(23, "Ложные маршруты", "Аномальный сектор", 22,
                "Переживи реверс и собери ядра.",
                "Каждый маршрут возвращает груз к центру разлома.",
                List.of(remove(TileType.VEST, 18), combo(2, 2)), plans(ObstacleType.CONVEYOR_LEFT, 16, 1), 0, LevelModifier.SHIFTING_CONVEYORS));
        levels.add(level(24, "Архив без номера", "Аномальный сектор", 23,
                "Разбери защитные слои архива.",
                "Внутри лежат отчёты о сменах, которые ещё не произошли.",
                List.of(obstacle(ObstacleType.TAPE, 8), obstacle(ObstacleType.LOCK, 8), score(1800)),
                concat(plans(ObstacleType.TAPE, 8, 1), plans(ObstacleType.LOCK, 8, 1)), 0, LevelModifier.PURPLE_STORM));
        levels.add(level(25, "Хранитель разлома", "Аномальный сектор", 24,
                "Разрушь защиту сущности из терминала.",
                "Фигура на экране повторяет каждое твоё движение.",
                List.of(boss("Хранитель разлома", 140), special(TileType.MEGA_CORE, 1)), concat(plans(ObstacleType.ICE, 8, 2), plans(ObstacleType.LOCK, 6, 1)), 0, LevelModifier.BOSS_SHIFT));

        levels.add(level(26, "Эпицентр", "Сердце Шторма", 23,
                "Очисти поле от ядер и повреждений.",
                "Шторм больше не скрывается. Весь склад становится его полем.",
                List.of(remove(TileType.PURPLE_CORE, 12), obstacle(ObstacleType.DAMAGED_BOX, 8)), plans(ObstacleType.DAMAGED_BOX, 8, 2), 0, LevelModifier.PURPLE_STORM));
        levels.add(level(27, "Нулевая накладная", "Сердце Шторма", 24,
                "Доставь заказы, которых не существует в базе.",
                "Получатель указан одним словом: «ВНУТРИ».",
                List.of(delivery(5), combo(2, 2)), concat(plans(ObstacleType.CONVEYOR_RIGHT, 16, 1), plans(ObstacleType.ICE, 6, 2)), 5, LevelModifier.SHIFTING_CONVEYORS));
        levels.add(level(28, "Коллапс мезонина", "Сердце Шторма", 25,
                "Разбери все типы блокировок в одной смене.",
                "Сектора склада накладываются друг на друга.",
                List.of(obstacle(ObstacleType.ICE, 6), obstacle(ObstacleType.LOCK, 6), obstacle(ObstacleType.DAMAGED_BOX, 6)),
                concat(plans(ObstacleType.ICE, 6, 2), plans(ObstacleType.LOCK, 6, 1), plans(ObstacleType.DAMAGED_BOX, 6, 2)), 0, LevelModifier.PURPLE_STORM));
        levels.add(level(29, "Последняя отгрузка", "Сердце Шторма", 24,
                "Подготовь финальную партию и набери рекорд.",
                "Ворота открываются прямо в фиолетовое небо.",
                List.of(delivery(5), score(2300), special(TileType.BOMB, 2)), plans(ObstacleType.TAPE, 10, 1), 5, LevelModifier.PURPLE_STORM));
        levels.add(level(30, "Сердце Фиолетового Шторма", "Сердце Шторма", 27,
                "Финальная смена. Используй всё, чему научился.",
                "Шторм обращается к тебе по имени. Осталось решить, кто завершит смену.",
                List.of(boss("Сердце Шторма", 190), remove(TileType.PURPLE_CORE, 18), combo(2, 2)),
                concat(plans(ObstacleType.ICE, 8, 2), plans(ObstacleType.LOCK, 6, 1), plans(ObstacleType.CONVEYOR_RIGHT, 16, 1)), 0, LevelModifier.PURPLE_STORM));

        return List.copyOf(levels);
    }

    private static LevelDefinition level(int number, String title, String zone, int moves,
                                         String description, String story, List<MissionSpec> missions,
                                         List<ObstaclePlan> obstacles, int deliveries, LevelModifier modifier) {
        return new LevelDefinition(number, title, zone, description, story, moves, missions, obstacles, deliveries, modifier);
    }

    private static List<ObstaclePlan> plans(ObstacleType type, int count, int health) {
        return List.of(new ObstaclePlan(type, count, health));
    }

    @SafeVarargs
    private static List<ObstaclePlan> concat(List<ObstaclePlan>... lists) {
        List<ObstaclePlan> result = new ArrayList<>();
        for (List<ObstaclePlan> list : lists) result.addAll(list);
        return result;
    }
}
