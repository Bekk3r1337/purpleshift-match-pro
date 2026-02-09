package purpleshift.core;

import java.util.List;

public class Level {
    private final int moves;
    private final List<Mission> missions;

    public Level(int moves, List<Mission> missions) {
        this.moves = moves;
        this.missions = missions;
    }

    public int getMoves() { return moves; }
    public List<Mission> getMissions() { return missions; }

    public boolean isCompleted() {
        for (Mission m : missions) if (!m.isCompleted()) return false;
        return true;
    }
}
