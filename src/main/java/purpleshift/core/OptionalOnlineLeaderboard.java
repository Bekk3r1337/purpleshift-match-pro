package purpleshift.core;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class OptionalOnlineLeaderboard implements LeaderboardService {
    private final URI endpoint;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();

    public OptionalOnlineLeaderboard() {
        String configured = System.getProperty("purpleshift.leaderboard.url", "").strip();
        endpoint = configured.isBlank() ? null : URI.create(configured);
    }

    @Override
    public CompletableFuture<Boolean> submit(ScoreSubmission s) {
        if (endpoint == null || s == null) return CompletableFuture.completedFuture(false);
        String json = "{\"playerId\":\"" + escape(s.playerId()) + "\",\"player\":\"" + escape(s.playerAlias())
                + "\",\"mode\":\"" + s.mode().name() + "\",\"level\":" + s.level() + ",\"score\":" + s.score()
                + ",\"seed\":" + s.boardSeed() + ",\"actions\":" + s.actions() + ",\"replay\":["
                + s.replayActions().stream().map(action -> "\"" + escape(action) + "\"").reduce((a, b) -> a + "," + b).orElse("")
                + "],\"replayHash\":\""
                + escape(s.replayHash()) + "\",\"version\":\"" + escape(s.clientVersion()) + "\"}";
        HttpRequest request = HttpRequest.newBuilder(endpoint.resolve("/v1/scores"))
                .timeout(Duration.ofSeconds(6)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .thenApply(response -> response.statusCode() >= 200 && response.statusCode() < 300)
                .exceptionally(error -> { RuntimeDiagnostics.logError("Онлайн-рейтинг недоступен", error); return false; });
    }

    @Override
    public CompletableFuture<List<Entry>> top(GameMode mode, int limit) {
        if (endpoint == null) return CompletableFuture.completedFuture(List.of());
        // Ответ сервера намеренно не разбирается без фиксированного серверного контракта.
        return CompletableFuture.completedFuture(List.of());
    }

    @Override public boolean online() { return endpoint != null; }

    private static String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
