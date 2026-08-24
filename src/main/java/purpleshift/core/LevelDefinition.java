package purpleshift.core;

import java.util.List;

public record LevelDefinition(
        int number,
        String title,
        String zone,
        String description,
        String story,
        int moves,
        List<MissionSpec> missions,
        List<ObstaclePlan> obstacles,
        int deliveryCrates,
        LevelModifier modifier
) {
    public LevelDefinition {
        if (number < 1 || moves < 1) throw new IllegalArgumentException("Invalid level");
        missions = List.copyOf(missions);
        obstacles = List.copyOf(obstacles);
        modifier = modifier == null ? LevelModifier.NONE : modifier;
    }

    public Level createSession() { return new Level(this); }
}
