package purpleshift.core;

import java.util.Map;

public class RemoveTileMission implements Mission {
    private final TileType target;
    private final int required;
    private int progress = 0;

    public RemoveTileMission(TileType target, int required) {
        this.target = target;
        this.required = required;
    }

    @Override
    public void onTilesRemoved(Map<TileType, Integer> removedCount) {
        progress += removedCount.getOrDefault(target, 0);
    }

    @Override
    public int progress() { return progress; }

    @Override
    public int required() { return required; }

    @Override
    public String objective() { return "Убрать: " + target.displayName(); }
}
