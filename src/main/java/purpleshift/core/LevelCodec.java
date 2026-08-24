package purpleshift.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

public final class LevelCodec {
    private static final String FORMAT = "1";

    private LevelCodec() {}

    public static void save(Path path, LevelDefinition level) throws IOException {
        Properties out = new Properties();
        out.setProperty("format", FORMAT);
        out.setProperty("number", Integer.toString(level.number()));
        out.setProperty("title", level.title());
        out.setProperty("zone", level.zone());
        out.setProperty("description", level.description());
        out.setProperty("story", level.story());
        out.setProperty("moves", Integer.toString(level.moves()));
        out.setProperty("deliveryCrates", Integer.toString(level.deliveryCrates()));
        out.setProperty("modifier", level.modifier().name());
        out.setProperty("missions.count", Integer.toString(level.missions().size()));
        for (int i = 0; i < level.missions().size(); i++) out.setProperty("mission." + i, encode(level.missions().get(i)));
        out.setProperty("obstacles.count", Integer.toString(level.obstacles().size()));
        for (int i = 0; i < level.obstacles().size(); i++) {
            ObstaclePlan plan = level.obstacles().get(i);
            out.setProperty("obstacle." + i, plan.type().name() + ";" + plan.count() + ";" + plan.health());
        }
        Path parent = path.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        try (OutputStream output = Files.newOutputStream(path)) { out.store(output, "PurpleShift custom level"); }
    }

    public static LevelDefinition load(Path path) throws IOException {
        Properties in = new Properties();
        try (InputStream input = Files.newInputStream(path)) { in.load(input); }
        int number = integer(in, "number", 50_000, 1, Integer.MAX_VALUE);
        int moves = integer(in, "moves", 22, 1, 999);
        int deliveries = integer(in, "deliveryCrates", 0, 0, 32);
        LevelModifier modifier = enumValue(LevelModifier.class, in.getProperty("modifier"), LevelModifier.NONE);
        List<MissionSpec> missions = new ArrayList<>();
        int missionCount = integer(in, "missions.count", 0, 0, 10);
        for (int i = 0; i < missionCount; i++) missions.add(decodeMission(in.getProperty("mission." + i, "")));
        if (missions.isEmpty()) missions.add(MissionSpec.score(1000));
        List<ObstaclePlan> obstacles = new ArrayList<>();
        int obstacleCount = integer(in, "obstacles.count", 0, 0, 10);
        for (int i = 0; i < obstacleCount; i++) {
            String[] parts = in.getProperty("obstacle." + i, "").split(";", -1);
            if (parts.length != 3) continue;
            ObstacleType type = enumValue(ObstacleType.class, parts[0], ObstacleType.NONE);
            if (type != ObstacleType.NONE) obstacles.add(new ObstaclePlan(type,
                    parse(parts[1], 1, 1, 32), parse(parts[2], 1, 1, 9)));
        }
        return new LevelDefinition(number, text(in, "title", "Пользовательская смена"), text(in, "zone", "Редактор"),
                text(in, "description", "Уровень из редактора"), text(in, "story", "Пользовательский маршрут"),
                moves, missions, obstacles, deliveries, modifier);
    }

    private static String encode(MissionSpec spec) {
        return spec.kind() + ";" + (spec.tile() == null ? "" : spec.tile().name()) + ";"
                + (spec.obstacle() == null ? "" : spec.obstacle().name()) + ";" + spec.required() + ";"
                + spec.threshold() + ";" + spec.name().replace(';', ',');
    }

    private static MissionSpec decodeMission(String value) {
        String[] p = value.split(";", -1);
        if (p.length != 6) throw new IllegalArgumentException("Некорректная миссия уровня");
        MissionSpec.Kind kind = enumValue(MissionSpec.Kind.class, p[0], MissionSpec.Kind.SCORE);
        TileType tile = p[1].isBlank() ? null : enumValue(TileType.class, p[1], null);
        ObstacleType obstacle = p[2].isBlank() ? null : enumValue(ObstacleType.class, p[2], null);
        return new MissionSpec(kind, tile, obstacle, parse(p[3], 1, 1, Integer.MAX_VALUE),
                parse(p[4], 0, 0, 99), p[5]);
    }

    private static String text(Properties in, String key, String fallback) {
        String value = in.getProperty(key, fallback).strip();
        return value.isBlank() ? fallback : value;
    }

    private static int integer(Properties in, String key, int fallback, int min, int max) {
        return parse(in.getProperty(key), fallback, min, max);
    }

    private static int parse(String value, int fallback, int min, int max) {
        try { return Math.max(min, Math.min(max, Integer.parseInt(value))); }
        catch (RuntimeException error) { return fallback; }
    }

    private static <T extends Enum<T>> T enumValue(Class<T> type, String value, T fallback) {
        try { return Enum.valueOf(type, value); }
        catch (RuntimeException error) { return fallback; }
    }
}
