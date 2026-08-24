package purpleshift.core;

public final class RouteVariantFactory {
    private RouteVariantFactory() {}

    public static LevelDefinition apply(LevelDefinition base, StoryRoute route) {
        if (base == null || route == null || route == StoryRoute.UNDECIDED || base.number() < 36) return base;
        boolean boss = base.missions().stream().anyMatch(mission -> mission.kind() == MissionSpec.Kind.BOSS);
        LevelModifier modifier = boss ? LevelModifier.BOSS_SHIFT : switch (route) {
            case ORDER -> LevelModifier.LOCKDOWN;
            case STORM -> LevelModifier.STORM_SURGE;
            case PEOPLE -> LevelModifier.NIGHT_SHIFT;
            case UNDECIDED -> base.modifier();
        };
        int moveBonus = route == StoryRoute.PEOPLE ? 2 : route == StoryRoute.ORDER ? 1 : 0;
        String routeStory = switch (route) {
            case ORDER -> " Маршрут Порядка активирует дополнительные блокировки протокола.";
            case STORM -> " Маршрут Шторма ускоряет появление аномальных кристаллов.";
            case PEOPLE -> " Маршрут Смены даёт больше ходов, но переводит сектор в ночной режим.";
            case UNDECIDED -> "";
        };
        return new LevelDefinition(base.number(), base.title(), base.zone(), base.description(), base.story() + routeStory,
                base.moves() + moveBonus, base.missions(), base.obstacles(), base.deliveryCrates(), modifier);
    }
}
