package model.creep;

import game.GameClock;
import map.Room;
import model.Enemy;
import model.pickup.AmmoPickup;
import model.pickup.Pickup;

import java.util.List;

public abstract class Creep extends Enemy {
    public enum LootTier {
        NONE,
        LIGHT,
        HEAVY
    }

    private static final long STAGGER_DURATION_NANOS = 100_000_000L;
    private static final long STAGGER_COOLDOWN_NANOS = 400_000_000L;

    private long lastStaggerTime = GameClock.nanos() - STAGGER_COOLDOWN_NANOS;
    private AmmoPickup.Kind dropAmmoKind = AmmoPickup.Kind.PISTOL;

    protected Creep(String name, int maxHp, int speed, int damage, double detectionRange, double hitboxRadius) {
        super(name, maxHp, speed, damage, detectionRange, hitboxRadius);
    }

    public final void setDropAmmoKind(AmmoPickup.Kind dropAmmoKind) {
        if (dropAmmoKind != null) {
            this.dropAmmoKind = dropAmmoKind;
        }
    }

    public final AmmoPickup.Kind getDropAmmoKind() {
        return dropAmmoKind;
    }

    protected LootTier getLootTier() {
        return LootTier.LIGHT;
    }

    @Override
    protected final void onDamaged() {
        super.onDamaged();
        long now = GameClock.nanos();
        if (!isDead() && now - lastStaggerTime >= STAGGER_COOLDOWN_NANOS) {
            lastStaggerTime = now;
        }
    }

    @Override
    public List<Pickup> createDeathDrops(Room room) {
        return CreepLootHelper.createDrops(this, room, getLootTier(), dropAmmoKind);
    }

    public final boolean isStaggered() {
        return !isDead() && GameClock.nanos() - lastStaggerTime < STAGGER_DURATION_NANOS;
    }
}
