package model.creep;

import model.Enemy;

public abstract class Creep extends Enemy {
    private static final long STAGGER_DURATION_NANOS = 100_000_000L;
    private static final long STAGGER_COOLDOWN_NANOS = 400_000_000L;

    private long lastStaggerTime = System.nanoTime() - STAGGER_COOLDOWN_NANOS;

    protected Creep(String name, int maxHp, int speed, int damage, double detectionRange, double hitboxRadius) {
        super(name, maxHp, speed, damage, detectionRange, hitboxRadius);
    }

    @Override
    protected final void onDamaged() {
        long now = System.nanoTime();
        if (!isDead() && now - lastStaggerTime >= STAGGER_COOLDOWN_NANOS) {
            lastStaggerTime = now;
        }
    }

    public final boolean isStaggered() {
        return !isDead() && System.nanoTime() - lastStaggerTime < STAGGER_DURATION_NANOS;
    }
}
