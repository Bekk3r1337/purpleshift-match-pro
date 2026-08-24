package purpleshift.ui;

import javafx.scene.media.AudioClip;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import purpleshift.core.GameProgress;

import java.net.URL;

final class AudioManager {
    private MediaPlayer music;
    private AudioClip swap;
    private AudioClip match;
    private double sfxVolume = 1.0;

    void load(GameProgress progress) {
        sfxVolume = progress.sfxVolume();
        try {
            URL resource = AudioManager.class.getResource("/audio/background.mp3");
            if (resource != null) {
                music = new MediaPlayer(new Media(resource.toExternalForm()));
                music.setCycleCount(MediaPlayer.INDEFINITE);
                music.setVolume(progress.musicEnabled() ? progress.musicVolume() : 0);
                music.play();
            }
        } catch (RuntimeException error) {
            System.err.println("PurpleShift: background music unavailable: " + error.getMessage());
        }
        swap = loadClip("/audio/swap.mp3", progress.sfxVolume());
        match = loadClip("/audio/match.wav", progress.sfxVolume());
    }

    private AudioClip loadClip(String path, double volume) {
        try {
            URL resource = AudioManager.class.getResource(path);
            if (resource == null) return null;
            AudioClip clip = new AudioClip(resource.toExternalForm());
            clip.setVolume(volume);
            return clip;
        } catch (RuntimeException error) {
            System.err.println("PurpleShift: sound unavailable: " + error.getMessage());
            return null;
        }
    }

    void applySettings(GameProgress progress) {
        sfxVolume = progress.sfxVolume();
        if (music != null) music.setVolume(progress.musicEnabled() ? progress.musicVolume() : 0);
        if (swap != null) swap.setVolume(progress.sfxVolume());
        if (match != null) match.setVolume(progress.sfxVolume());
    }

    void playSwap() { if (swap != null) swap.play(); }
    void playMatch() { if (match != null) match.play(); }
    void playExplosion() { if (match != null) match.play(sfxVolume, 0, 0.72, 0, 5); }
    void playAchievement() { if (match != null) match.play(sfxVolume, 0, 1.6, 0, 10); }
    void dispose() { if (music != null) music.dispose(); }
}
