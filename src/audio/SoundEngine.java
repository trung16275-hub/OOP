package audio;

/**
 * Contract for game audio playback and mixer state.
 * Exposed as an interface so gameplay and UI tests can inject a mock or spy implementation.
 */
public interface SoundEngine {

    /** Plays a one-shot sound effect at its configured base gain. */
    void play(SoundId id);

    /** Plays a one-shot sound effect with an additional linear gain multiplier (0.0 to 1.0+). */
    void play(SoundId id, float gainScale);

    /** Starts a continuous SFX loop (such as player footsteps) if not already playing. */
    void playLoop(SoundId id);

    /** Stops a continuous SFX loop if currently playing. */
    void stopLoop(SoundId id);

    /** Stops all active non-ambient SFX loops (e.g. footsteps on death or screen exit). */
    void stopAllSfxLoops();

    /** Switches the primary looping ambient track (or stops it when {@code id} is null). */
    void setAmbient(SoundId id);

    /** Switches the secondary overlay ambient loop (e.g. Boss Room tension), or stops when null. */
    void setOverlayAmbient(SoundId id);

    /** Returns the current master volume in [0.0, 1.0]. */
    float getMasterVolume();

    /** Sets the master volume in [0.0, 1.0] and updates all active voices immediately. */
    void setMasterVolume(float volume);

    /** Returns the current ambient bus volume in [0.0, 1.0]. */
    float getAmbientVolume();

    /** Sets the ambient bus volume in [0.0, 1.0] and updates active ambient channels immediately. */
    void setAmbientVolume(float volume);

    /** Returns the current SFX/UI bus volume in [0.0, 1.0]. */
    float getSfxVolume();

    /** Sets the SFX/UI bus volume in [0.0, 1.0] and updates active SFX voices immediately. */
    void setSfxVolume(float volume);

    /** Returns whether all audio output is currently muted. */
    boolean isMuted();

    /** Enables or disables global audio mute and updates all active voices immediately. */
    void setMuted(boolean muted);

    /** Toggles global audio mute and returns the new muted state. */
    default boolean toggleMute() {
        boolean next = !isMuted();
        setMuted(next);
        return next;
    }

    /** Preloads configured audio assets asynchronously to avoid first-trigger frame hitches. */
    default void preloadAsync() {
    }

    /** Releases all audio hardware lines and stops playback cleanly. */
    void close();
}
