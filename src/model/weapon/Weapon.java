package model.weapon;

import map.Room;
import model.Projectile;
import model.player.Player;

import java.util.function.Consumer;

/**
 * Base abstraction for all held player weapons and consumables.
 */
public abstract class Weapon {
    private static final int DEFAULT_ATTACK_ANIM_MS = 320;

    private final String name;
    private final int damage;

    protected Weapon(String name, int damage) {
        this.name = name;
        this.damage = damage;
    }

    public String getName() {
        return name;
    }

    public int getDamage() {
        return damage;
    }

    /** Advances per-tick timers such as active firearm reloads. */
    public void update() {
    }

    /** Begins reloading if supported and ammo conditions allow; returns {@code true} when started. */
    public boolean startReload() {
        return false;
    }

    /** Cancels any in-progress reload timer without modifying ammo counts. */
    public void cancelReload() {
    }

    /** Returns whether the weapon can make an attack; unlimited weapons use the default. */
    public boolean consumeAmmo() {
        return true;
    }

    public long getAttackCooldownNanos() {
        return 0;
    }

    public int addAmmo(AmmoKind kind, int rounds) {
        return 0;
    }

    /** Adds a matching pickup to this weapon's existing inventory slot when supported. */
    public boolean tryStack(Weapon incoming) {
        return false;
    }

    /** Attempts to trigger an attack or item use in the current room. */
    public abstract boolean tryAttack(Player attacker, Room room, Consumer<Projectile> spawnProjectile);

    /** Returns the duration (ms) to play the player attack animation after a successful use. */
    public int getAttackAnimationDurationMs() {
        return DEFAULT_ATTACK_ANIM_MS;
    }

    /** Returns {@code true} if using this item plays the interact animation instead of an attack swing/shot. */
    public boolean usesInteractAnimationOnAttack() {
        return false;
    }

    /** Returns {@code true} if the player may activate this item while grabbed (e.g., Almond Water). */
    public boolean canUseWhileGrabbed() {
        return false;
    }

    /** Returns optional HUD ammunition readout text (e.g. {@code "15 / 30"}), or {@code null} when unused. */
    public String getAmmoHudText() {
        return null;
    }

    /** Returns whether this weapon is actively reloading. */
    public boolean isReloading() {
        return false;
    }

    /** Returns normalized reload completion progress in {@code [0, 1]}. */
    public double getReloadProgress() {
        return 0.0;
    }

    /** Sprite-set key used to animate the player while holding this weapon. */
    public String getPlayerSpriteKey() {
        return "player_unarmed";
    }

    /** Optional override animation key for idle/walk while holding this item (e.g. Almond Water). */
    public String getHoldAnimationKey() {
        return null;
    }
}
