package purpleshift.core;

import java.util.List;

public record ScoreSubmission(
        String playerId,
        String playerAlias,
        GameMode mode,
        int level,
        int score,
        long boardSeed,
        int actions,
        List<String> replayActions,
        String replayHash,
        String clientVersion
) {
    public ScoreSubmission {
        replayActions = replayActions == null ? List.of() : List.copyOf(replayActions);
    }
}
