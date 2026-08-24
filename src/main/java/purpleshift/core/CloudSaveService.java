package purpleshift.core;

import java.util.concurrent.CompletableFuture;

public interface CloudSaveService {
    CompletableFuture<Boolean> upload(GameProgress progress);
    boolean available();
}
