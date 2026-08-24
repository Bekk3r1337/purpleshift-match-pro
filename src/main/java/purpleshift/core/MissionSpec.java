package purpleshift.core;

public record MissionSpec(
        Kind kind,
        TileType tile,
        ObstacleType obstacle,
        int required,
        int threshold,
        String name
) {
    public enum Kind { REMOVE, CREATE_SPECIAL, COMBO, SCORE, DELIVERY, CLEAR_OBSTACLE, BOSS }

    public MissionSpec {
        if (kind == null || required < 1) throw new IllegalArgumentException("Invalid mission");
        name = name == null ? "" : name;
    }

    public static MissionSpec remove(TileType type, int count) {
        return new MissionSpec(Kind.REMOVE, type, null, count, 0, "");
    }
    public static MissionSpec special(TileType type, int count) {
        return new MissionSpec(Kind.CREATE_SPECIAL, type, null, count, 0, "");
    }
    public static MissionSpec combo(int depth, int count) {
        return new MissionSpec(Kind.COMBO, null, null, count, depth, "");
    }
    public static MissionSpec score(int score) {
        return new MissionSpec(Kind.SCORE, null, null, score, 0, "");
    }
    public static MissionSpec delivery(int count) {
        return new MissionSpec(Kind.DELIVERY, TileType.DELIVERY_CRATE, null, count, 0, "");
    }
    public static MissionSpec obstacle(ObstacleType type, int count) {
        return new MissionSpec(Kind.CLEAR_OBSTACLE, null, type, count, 0, "");
    }
    public static MissionSpec boss(String name, int health) {
        return new MissionSpec(Kind.BOSS, null, null, health, 0, name);
    }

    public Mission create() {
        return switch (kind) {
            case REMOVE -> new RemoveTileMission(tile, required);
            case CREATE_SPECIAL -> new CreateSpecialMission(tile, required);
            case COMBO -> new ComboMission(threshold, required);
            case SCORE -> new ScoreMission(required);
            case DELIVERY -> new DeliveryMission(required);
            case CLEAR_OBSTACLE -> new ClearObstacleMission(obstacle, required);
            case BOSS -> new BossMission(name, required);
        };
    }
}
