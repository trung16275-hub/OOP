package game;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Pausable monotonic simulation clock shared by gameplay systems, enemies,
 * timers, and sprite animation playback.
 * <p>
 * Defaults to bound simulation mode starting at {@link #INITIAL_NANOS} when
 * bound via {@link #bind(GameClock)} or {@link #installDefault()}, and falls
 * back safely to a monotonic simulation clock rather than stalling or wrapping
 * negative. Audio hardware voice cooldowns continue to use wall-clock time
 * directly so audio pacing never stalls when the game is paused.
 */
public final class GameClock {

    /**
     * Maximum simulation time step accepted per advance call (50 ms) to prevent
     * tunneling or timer spikes across frame stalls.
     */
    public static final double MAX_STEP_SECONDS = 0.05;

    /**
     * Initial non-zero baseline (1000 seconds in nanos) so relative cooldown
     * comparisons such as {@code now - lastAttack >= cooldown} never start near
     * zero or appear already expired on spawn.
     */
    public static final long INITIAL_NANOS = 1_000_000_000_000L;

    private static final long NANOS_PER_SECOND = 1_000_000_000L;
    private static final long NANOS_PER_MILLI = 1_000_000L;

    private static final GameClock FALLBACK_CLOCK = new GameClock(true);
    private static volatile GameClock activeClock = FALLBACK_CLOCK;

    private final boolean systemBacked;
    private final AtomicLong simulationNanos = new AtomicLong(INITIAL_NANOS);
    private volatile boolean paused;

    /**
     * Creates an independent pausable simulation clock initialized at
     * {@link #INITIAL_NANOS}.
     */
    public GameClock() {
        this(false);
    }

    private GameClock(boolean systemBacked) {
        this.systemBacked = systemBacked;
    }

    /**
     * Binds {@code clock} as the active global clock read by simulation and
     * rendering helpers. Passing {@code null} resets to the system-backed
     * fallback clock.
     *
     * @param clock simulation clock to bind, or {@code null} for system clock
     */
    public static void bind(GameClock clock) {
        activeClock = (clock != null) ? clock : FALLBACK_CLOCK;
    }

    /**
     * Restores the global clock to the default system-backed fallback clock.
     */
    public static void useSystemClock() {
        activeClock = FALLBACK_CLOCK;
    }

    /**
     * Returns the current timestamp in nanoseconds from the active clock.
     *
     * @return current simulation or fallback monotonic timestamp in nanoseconds
     */
    public static long nanos() {
        return activeClock.currentNanos();
    }

    /**
     * Returns the current timestamp in milliseconds from the active clock.
     *
     * @return current simulation or fallback monotonic timestamp in milliseconds
     */
    public static long millis() {
        return nanos() / NANOS_PER_MILLI;
    }

    /**
     * Returns the timestamp in nanoseconds maintained by this clock instance.
     *
     * @return current clock value in nanoseconds
     */
    public long currentNanos() {
        if (systemBacked) {
            return System.nanoTime();
        }
        return simulationNanos.get();
    }

    /**
     * Returns the timestamp in milliseconds maintained by this clock instance.
     *
     * @return current clock value in milliseconds
     */
    public long currentMillis() {
        return currentNanos() / NANOS_PER_MILLI;
    }

    /**
     * Returns whether the currently active global clock is paused.
     *
     * @return {@code true} if the active global clock is paused
     */
    public static boolean isClockPaused() {
        return activeClock.isPaused();
    }

    /**
     * Sets whether {@link #advance(double)} should freeze this simulation clock.
     *
     * @param paused {@code true} to pause time progression
     */
    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    /**
     * Returns whether this simulation clock is currently paused.
     *
     * @return {@code true} if paused
     */
    public boolean isPaused() {
        return paused;
    }

    /**
     * Advances this simulation clock by up to {@link #MAX_STEP_SECONDS} seconds
     * when not paused. Non-positive or non-finite deltas and paused states do
     * not advance time and return {@code 0.0}.
     *
     * @param rawDtSeconds requested time delta in seconds
     * @return actual clamped step advanced in seconds, or {@code 0.0}
     */
    public double advance(double rawDtSeconds) {
        if (systemBacked || paused || !Double.isFinite(rawDtSeconds) || rawDtSeconds <= 0.0) {
            return 0.0;
        }
        double clampedDt = Math.min(rawDtSeconds, MAX_STEP_SECONDS);
        long deltaNanos = Math.max(1L, Math.round(clampedDt * NANOS_PER_SECOND));
        simulationNanos.addAndGet(deltaNanos);
        return clampedDt;
    }

    /**
     * Resets a simulation clock back to {@link #INITIAL_NANOS} and unpauses it.
     */
    public void reset() {
        paused = false;
        simulationNanos.set(INITIAL_NANOS);
    }
}
