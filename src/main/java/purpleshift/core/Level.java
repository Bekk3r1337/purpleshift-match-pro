package purpleshift.core;

import java.util.List;

public final class Level {
    private final LevelDefinition definition;
    private final List<Mission> missions;

    public Level(LevelDefinition definition) {
        this.definition = definition;
        this.missions = definition.missions().stream().map(MissionSpec::create).toList();
    }

    public LevelDefinition definition() { return definition; }
    public int getMoves() { return definition.moves(); }
    public List<Mission> getMissions() { return missions; }
    public boolean isCompleted() { return missions.stream().allMatch(Mission::isCompleted); }
    public double completionRatio() {
        return missions.stream().mapToDouble(Mission::completionRatio).average().orElse(0);
    }
}
