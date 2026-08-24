package purpleshift.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class CustomLevelRepository {
    private final Path directory;

    public CustomLevelRepository() {
        this(Path.of(System.getProperty("user.home"), ".purpleshift", "levels"));
    }

    CustomLevelRepository(Path directory) { this.directory = directory; }

    public Path save(LevelDefinition level) throws IOException {
        Files.createDirectories(directory);
        String safe = level.title().replaceAll("[^\\p{L}\\p{N}._-]+", "_");
        if (safe.isBlank()) safe = "level";
        Path path = directory.resolve(safe + ".pslevel");
        LevelCodec.save(path, level);
        return path;
    }

    public List<LevelDefinition> loadAll() {
        List<LevelDefinition> result = new ArrayList<>();
        try {
            Files.createDirectories(directory);
            try (var files = Files.list(directory)) {
                files.filter(path -> path.getFileName().toString().endsWith(".pslevel"))
                        .sorted(Comparator.comparing(Path::toString)).forEach(path -> {
                            try { result.add(LevelCodec.load(path)); }
                            catch (IOException | RuntimeException error) { RuntimeDiagnostics.logError("Ошибка уровня " + path, error); }
                        });
            }
        } catch (IOException error) {
            RuntimeDiagnostics.logError("Не удалось открыть каталог уровней", error);
        }
        return List.copyOf(result);
    }

    public Path directory() { return directory; }
}
