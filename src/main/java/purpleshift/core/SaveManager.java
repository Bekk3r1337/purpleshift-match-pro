package purpleshift.core;

import java.io.*;
import java.util.Properties;

public class SaveManager {

    private static final String SAVE_FILE = "purpleshift_save.properties";

    public static void save(int level, int score, double music, double sfx) {
        try {
            Properties p = load();
            if (p == null) p = new Properties();

            p.setProperty("level", String.valueOf(level));
            p.setProperty("score", String.valueOf(score));
            p.setProperty("musicVolume", String.valueOf(music));
            p.setProperty("sfxVolume", String.valueOf(sfx));

            store(p);
        } catch (Exception ignored) {}
    }

    public static void saveSettings(double music, double sfx, boolean musicEnabled) {
        try {
            Properties p = load();
            if (p == null) p = new Properties();

            p.setProperty("musicVolume", String.valueOf(music));
            p.setProperty("sfxVolume", String.valueOf(sfx));
            p.setProperty("musicEnabled", String.valueOf(musicEnabled));

            store(p);
        } catch (Exception ignored) {}
    }

    public static Properties load() {
        try (FileInputStream in = new FileInputStream(SAVE_FILE)) {
            Properties p = new Properties();
            p.load(in);
            return p;
        } catch (Exception e) {
            return new Properties();
        }
    }

    private static void store(Properties p) {
        try (FileOutputStream out = new FileOutputStream(SAVE_FILE)) {
            p.store(out, "PurpleShift Save Data");
        } catch (Exception ignored) {}
    }
}
