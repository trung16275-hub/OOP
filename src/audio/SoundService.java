package audio;

/**
 * Central access point for the active {@link SoundEngine}.
 * Supports dependency injection via {@link #setEngine(SoundEngine)} so automated tests can
 * verify sound triggers deterministically without touching audio hardware.
 */
public final class SoundService {
    private static volatile SoundEngine engine;

    private SoundService() {
    }

    /** Returns the active {@link SoundEngine}, lazily creating {@link AudioManager} by default. */
    public static SoundEngine get() {
        SoundEngine current = engine;
        if (current == null) {
            synchronized (SoundService.class) {
                current = engine;
                if (current == null) {
                    current = new AudioManager();
                    engine = current;
                }
            }
        }
        return current;
    }

    /** Replaces the active engine (intended for unit tests or custom audio backends). */
    public static synchronized void setEngine(SoundEngine customEngine) {
        if (engine != null && engine != customEngine) {
            engine.close();
        }
        engine = customEngine;
    }

    /** Resets the engine to null so the next {@link #get()} initializes a fresh default instance. */
    public static synchronized void reset() {
        if (engine != null) {
            engine.close();
            engine = null;
        }
    }

    public static void play(SoundId id) {
        get().play(id);
    }

    public static void play(SoundId id, float gainScale) {
        get().play(id, gainScale);
    }

    public static void playLoop(SoundId id) {
        get().playLoop(id);
    }

    public static void stopLoop(SoundId id) {
        get().stopLoop(id);
    }

    public static void stopAllSfxLoops() {
        get().stopAllSfxLoops();
    }

    public static void setAmbient(SoundId id) {
        get().setAmbient(id);
    }

    public static void setOverlayAmbient(SoundId id) {
        get().setOverlayAmbient(id);
    }
}
