package model.boss;

import game.GameClock;
import model.Enemy;

public abstract class Boss extends Enemy implements BossEncounterMember {
    private static final long HIT_FLASH_NANOS = 90_000_000L;
    private long hitFlashEndTime;

    protected Boss(String name, int maxHp, int speed, int damage, double detectionRange, double hitboxRadius) {
        super(name, maxHp, speed, damage, detectionRange, hitboxRadius);
    }

    @Override
    protected void onDamaged() {
        if (!isDead()) {
            hitFlashEndTime = GameClock.nanos() + HIT_FLASH_NANOS;
        }
    }

    @Override
    public final boolean isHitFlashing() {
        return !isDead() && hitFlashEndTime != 0L && GameClock.nanos() < hitFlashEndTime;
    }

    @Override
    public String getHealthBarTitle() {
        return getName();
    }

    @Override
    public boolean isHealthBarEnraged() {
        return false;
    }

    /** Returns an optional HP-ratio threshold marker in (0, 1), or a negative value when unused. */
    @Override
    public double getHealthBarMarkerRatio() {
        return -1.0;
    }
}
