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
    public boolean isCompleted() { return progress >= required; }
    @Override

    public String getText() {

        String name = prettyName(target);
        String bar = progressBar(progress, required);

        if (isCompleted()) {
            return "✅ Удалить " + name + "  " + bar;
        }

        return "Удалить " + name + "  " + bar;
    }

    private String progressBar(int value, int max) {

        int total = 10;
        int filled = (int)((double)value / max * total);

        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < total; i++) {
            sb.append(i < filled ? "■" : "□");
        }

        sb.append("] ").append(value).append("/").append(max);

        return sb.toString();
    }

    private String prettyName(TileType type) {
        return switch (type) {
            case GOFRA -> "гофру";
            case BARCODE -> "штрихкоды";
            case VEST -> "жилеты";
            case PURPLE_BOX -> "фиолетовые коробки";
            case ROHLYA -> "рохли";
            case FORM -> "форму";
            default -> type.name().toLowerCase();
        };
    }
}

