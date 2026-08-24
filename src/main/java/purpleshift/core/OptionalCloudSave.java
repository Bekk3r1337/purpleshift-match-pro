package purpleshift.core;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

public final class OptionalCloudSave implements CloudSaveService {
    private final URI endpoint;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();

    public OptionalCloudSave() {
        String value = System.getProperty("purpleshift.cloud.url", "").strip();
        endpoint = value.isBlank() ? null : URI.create(value);
    }

    @Override
    public CompletableFuture<Boolean> upload(GameProgress progress) {
        if (endpoint == null || progress == null) return CompletableFuture.completedFuture(false);
        String payload = SaveManager.exportPayload(progress);
        HttpRequest request = HttpRequest.newBuilder(endpoint.resolve("/v1/cloud-save/" + progress.playerId()))
                .timeout(Duration.ofSeconds(6)).header("Content-Type", "text/plain; charset=UTF-8")
                .PUT(HttpRequest.BodyPublishers.ofString(payload)).build();
        return client.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .thenApply(response -> response.statusCode() >= 200 && response.statusCode() < 300)
                .exceptionally(error -> { RuntimeDiagnostics.logError("Облачное сохранение недоступно", error); return false; });
    }

    @Override public boolean available() { return endpoint != null; }
}
