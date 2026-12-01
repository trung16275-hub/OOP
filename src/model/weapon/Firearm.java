package model.weapon;

import java.util.function.Consumer;
import java.util.concurrent.TimeUnit;
import map.Room;
import model.Projectile;
import model.pickup.AmmoPickup;
import model.player.Player;

public abstract class Firearm extends Weapon {
    private static final int DAMAGE = 1;
    private static final int MAGAZINE_SIZE = 30;
    private final AmmoPickup.Kind ammoKind;
    private final long shotIntervalNanos;
    private final double bulletSpeed;
    private int ammo;

    protected Firearm(String name, AmmoPickup.Kind ammoKind, long shotIntervalMs, double bulletSpeed,
                      boolean loaded) {
        super(name, DAMAGE);
        if (shotIntervalMs < 0 || !Double.isFinite(bulletSpeed) || bulletSpeed <= 0) {
            throw new IllegalArgumentException("Shot interval must be non-negative and bullet speed must be finite and positive.");
        }
        this.ammoKind = ammoKind;
        this.shotIntervalNanos = TimeUnit.MILLISECONDS.toNanos(shotIntervalMs);
        this.bulletSpeed = bulletSpeed;
        this.ammo = loaded ? MAGAZINE_SIZE : 0;
    }

    public int getAmmo() {
        return ammo;
    }

    public int getMagazineSize() {
        return MAGAZINE_SIZE;
    }

    public boolean hasAmmo() {
        return ammo > 0;
    }

    public int addAmmo(int rounds) {
        int added = Math.min(Math.max(0, rounds), MAGAZINE_SIZE - ammo);
        ammo += added;
        return added;
    }

    @Override
    public int addAmmo(AmmoPickup.Kind kind, int rounds) {
        return kind == ammoKind ? addAmmo(rounds) : 0;
    }

    @Override
    public boolean consumeAmmo() {
        if (!hasAmmo()) {
            return false;
        }
        ammo--;
        return true;
    }

    @Override
    public long getAttackCooldownNanos() {
        return shotIntervalNanos;
    }

    @Override
    public boolean tryAttack(Player attacker, Room room, Consumer<Projectile> spawnProjectile) {
        if (!consumeAmmo()) {
            return false;
        }
        spawnProjectile.accept(new Projectile(attacker.getCenterX(), attacker.getCenterY(),
                attacker.getAimX(), attacker.getAimY(), bulletSpeed, getDamage()));
        return true;
    }
}
