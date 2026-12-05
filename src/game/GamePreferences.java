package game;

import audio.AudioConfig;
import audio.SoundEngine;
import audio.SoundService;

import java.util.prefs.Preferences;

/**
 * Persists user audio and display settings across launches using {@link Preferences},
 * degrading gracefully if preference storage is unavailable.
 */
public final class GamePreferences {
    static final String KEY_MASTER_VOL = "audio.masterVolume";
    static final String KEY_AMBIENT_VOL = "audio.ambientVolume";
    static final String KEY_SFX_VOL = "audio.sfxVolume";
    static final String KEY_MUTED = "audio.muted";
    static final String KEY_FULLSCREEN = "display.fullscreen";

    private GamePreferences() {
    }

    private static Preferences defaultNode() {
        return Preferences.userNodeForPackage(MainGame.class);
    }

    public static void loadAudioSettings(SoundEngine engine) {
        if (engine == null) {
            return;
        }
        try {
            loadAudioSettings(defaultNode(), engine);
        } catch (RuntimeException ignored) {
        }
    }

    public static void loadAudioSettings(Preferences prefs, SoundEngine engine) {
        if (prefs == null || engine == null) {
            return;
        }
        float master = prefs.getFloat(KEY_MASTER_VOL, engine.getMasterVolume());
        float ambient = prefs.getFloat(KEY_AMBIENT_VOL, engine.getAmbientVolume());
        float sfx = prefs.getFloat(KEY_SFX_VOL, engine.getSfxVolume());
        boolean muted = prefs.getBoolean(KEY_MUTED, engine.isMuted());

        engine.setMasterVolume(AudioConfig.clamp01(master));
        engine.setAmbientVolume(AudioConfig.clamp01(ambient));
        engine.setSfxVolume(AudioConfig.clamp01(sfx));
        engine.setMuted(muted);
    }

    public static void saveAudioSettings(SoundEngine engine) {
        if (engine == null) {
            return;
        }
        try {
            saveAudioSettings(defaultNode(), engine);
        } catch (RuntimeException ignored) {
        }
    }

    public static void saveAudioSettings(Preferences prefs, SoundEngine engine) {
        if (prefs == null || engine == null) {
            return;
        }
        prefs.putFloat(KEY_MASTER_VOL, AudioConfig.clamp01(engine.getMasterVolume()));
        prefs.putFloat(KEY_AMBIENT_VOL, AudioConfig.clamp01(engine.getAmbientVolume()));
        prefs.putFloat(KEY_SFX_VOL, AudioConfig.clamp01(engine.getSfxVolume()));
        prefs.putBoolean(KEY_MUTED, engine.isMuted());
    }

    public static void saveAudioSettings() {
        saveAudioSettings(SoundService.get());
    }

    public static boolean loadFullscreen(boolean fallback) {
        try {
            return loadFullscreen(defaultNode(), fallback);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    public static boolean loadFullscreen(Preferences prefs, boolean fallback) {
        return prefs == null ? fallback : prefs.getBoolean(KEY_FULLSCREEN, fallback);
    }

    public static void saveFullscreen(boolean fullscreen) {
        try {
            saveFullscreen(defaultNode(), fullscreen);
        } catch (RuntimeException ignored) {
        }
    }

    public static void saveFullscreen(Preferences prefs, boolean fullscreen) {
        if (prefs != null) {
            prefs.putBoolean(KEY_FULLSCREEN, fullscreen);
        }
    }
}
