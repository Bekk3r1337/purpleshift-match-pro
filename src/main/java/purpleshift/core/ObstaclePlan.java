package purpleshift.core;

public record ObstaclePlan(ObstacleType type, int count, int health) {
    public ObstaclePlan {
        if (type == null || type == ObstacleType.NONE) throw new IllegalArgumentException("Obstacle type required");
        if (count < 0 || health < 1) throw new IllegalArgumentException("Invalid obstacle plan");
    }
}
