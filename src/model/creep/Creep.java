package model.creep;

import game.GameClock;
import model.Enemy;

public abstract class Creep extends Enemy {
    private static final long STAGGER_DURATION_NANOS = 100_000_000L;
    private static final long STAGGER_COOLDOWN_NANOS = 400_000_000L;

    private long lastStaggerTime = GameClock.nanos() - STAGGER_COOLDOWN_NANOS;

    protected Creep(String name, int maxHp, int speed, int damage, double detectionRange, double hitboxRadius) {
        super(name, maxHp, speed, damage, detectionRange, hitboxRadius);
    }

    @Override
    protected final void onDamaged() {
        long now = GameClock.nanos();
        if (!isDead() && now - lastStaggerTime >= STAGGER_COOLDOWN_NANOS) {
            lastStaggerTime = now;
        }
    }

    public final boolean isStaggered() {
        return !isDead() && GameClock.nanos() - lastStaggerTime < STAGGER_DURATION_NANOS;
    }
}
