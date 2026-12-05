package model.player;

import game.GameClock;

import java.util.HashMap;
import java.util.Map;

/**
 * Manages temporary movement slows and positive stimulant buffs (movement speed
 * and attack-rate multipliers) on a combatant.
 */
public final class MovementEffects {
    private record TimedEffect(double speedMultiplier, double attackRateMultiplier, long expiresAtNanos) {
    }

    private final Map<Object, TimedEffect> slows = new HashMap<>();
    private final Map<Object, TimedEffect> buffs = new HashMap<>();

    public void applySlow(Object source, double multiplier, long durationNanos) {
        if (source == null || !(multiplier >= 0 && multiplier < 1) || durationNanos <= 0) {
            throw new IllegalArgumentException("Slow requires a source, a multiplier in [0, 1), and a positive duration");
        }
        slows.put(source, new TimedEffect(multiplier, 1.0, GameClock.nanos() + durationNanos));
    }

    /** Applies a timed movement-speed and attack-rate stimulant buff. */
    public void applyBuff(Object source, double speedMultiplier, double attackRateMultiplier, long durationNanos) {
        if (source == null || speedMultiplier < 1.0 || attackRateMultiplier < 1.0 || durationNanos <= 0) {
            throw new IllegalArgumentException(
                    "Buff requires a source, multipliers >= 1.0, and a positive duration");
        }
        buffs.put(source, new TimedEffect(speedMultiplier, attackRateMultiplier, GameClock.nanos() + durationNanos));
    }

    public double getSpeedMultiplier() {
        long now = GameClock.nanos();
        slows.values().removeIf(e -> now - e.expiresAtNanos() >= 0);
        buffs.values().removeIf(e -> now - e.expiresAtNanos() >= 0);

        double slow = 1.0;
        for (TimedEffect effect : slows.values()) {
            slow = Math.min(slow, effect.speedMultiplier());
        }
        double boost = 1.0;
        for (TimedEffect effect : buffs.values()) {
            boost = Math.max(boost, effect.speedMultiplier());
        }
        return slow * boost;
    }

    /** Returns the highest active attack-rate multiplier ({@code >= 1.0}). */
    public double getAttackRateMultiplier() {
        long now = GameClock.nanos();
        buffs.values().removeIf(e -> now - e.expiresAtNanos() >= 0);
        double rate = 1.0;
        for (TimedEffect effect : buffs.values()) {
            rate = Math.max(rate, effect.attackRateMultiplier());
        }
        return rate;
    }

    /** Returns {@code true} if a positive movement/attack stimulant buff is active. */
    public boolean hasActiveBuff() {
        long now = GameClock.nanos();
        buffs.values().removeIf(e -> now - e.expiresAtNanos() >= 0);
        return !buffs.isEmpty();
    }

    public void removeSlow(Object source) {
        slows.remove(source);
    }

    public void clear() {
        slows.clear();
        buffs.clear();
    }
}
