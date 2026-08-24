package purpleshift.core;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public interface LeaderboardService {
    record Entry(String player, int score, int level, String mode) {}
    CompletableFuture<Boolean> submit(ScoreSubmission submission);
    CompletableFuture<List<Entry>> top(GameMode mode, int limit);
    boolean online();
}
