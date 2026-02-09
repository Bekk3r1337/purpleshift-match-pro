package purpleshift.core;

import java.util.EnumMap;
import java.util.Map;

public interface Mission {

    // removedCount: сколько каких тайлов реально удалили (по факту)
    default void onTilesRemoved(Map<TileType, Integer> removedCount) {}

    // какие спец-тайлы создали (за матч 4/5 или T/L)
    default void onSpecialCreated(TileType specialType) {}

    // depth: 0 = не комбо, 1 = первое комбо, 2+ = ультра
    default void onCombo(int depth) {}

    boolean isCompleted();
    String getText(); // “Удалить 20 GOFRA (12/20)”
}
