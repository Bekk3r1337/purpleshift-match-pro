package purpleshift.core;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

public final class RuntimeDiagnostics {
    private static final long MAX_LOG_SIZE = 1_000_000;
    private static final Path LOG_DIR = Path.of(System.getProperty("user.home"), ".purpleshift", "logs");
    private static final Path LOG_FILE = LOG_DIR.resolve("purpleshift.log");

    private RuntimeDiagnostics() {}

    public static void installGlobalHandler() {
        rotateIfNeeded();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> logError("Необработанная ошибка в " + thread.getName(), error));
        log("Запуск PurpleShift Match PRO " + System.getProperty("java.version") + " / " + System.getProperty("os.name"));
    }

    public static boolean runSelfCheck() {
        installGlobalHandler();
        try {
            Path saveParent = SaveManager.savePath().toAbsolutePath().getParent();
            if (saveParent != null) Files.createDirectories(saveParent);
            if (RuntimeDiagnostics.class.getResource("/images/background.png") == null) {
                throw new IllegalStateException("Не найден обязательный ресурс background.png");
            }
            log("SELF-CHECK OK");
            System.out.println("PurpleShift Match PRO self-check: OK");
            return true;
        } catch (RuntimeException | IOException error) {
            logError("SELF-CHECK FAILED", error);
            System.err.println("PurpleShift Match PRO self-check: FAILED - " + error.getMessage());
            return false;
        }
    }

    public static Path logFile() { return LOG_FILE; }

    public static synchronized void log(String message) {
        try {
            Files.createDirectories(LOG_DIR);
            Files.writeString(LOG_FILE, Instant.now() + " " + message + System.lineSeparator(),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {}
    }

    public static void logError(String message, Throwable error) {
        StringWriter buffer = new StringWriter();
        error.printStackTrace(new PrintWriter(buffer));
        log(message + System.lineSeparator() + buffer);
    }

    private static void rotateIfNeeded() {
        try {
            if (Files.exists(LOG_FILE) && Files.size(LOG_FILE) > MAX_LOG_SIZE) {
                Files.move(LOG_FILE, LOG_DIR.resolve("purpleshift-previous.log"), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ignored) {}
    }
}
