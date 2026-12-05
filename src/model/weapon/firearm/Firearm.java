package model.weapon.firearm;

import audio.SoundId;
import audio.SoundService;
import java.util.function.Consumer;
import java.util.concurrent.TimeUnit;
import map.Room;
import model.combatant.Projectile;
import model.pickup.AmmoPickup;
import model.combatant.player.Player;
import model.weapon.Weapon;

public abstract class Firearm extends Weapon {
    private static final int DEFAULT_MAGAZINE_SIZE = 30;
    private static final long DEFAULT_RELOAD_DURATION_MS = 900L;
    private final AmmoPickup.Kind ammoKind;
    private final long shotIntervalNanos;
    private final double bulletSpeed;
    private final int magazineSize;
    private final long reloadDurationNanos;
    private int ammo;
    private int reserveAmmo;
    private long reloadEndNanos;

    protected Firearm(String name, int damage, AmmoPickup.Kind ammoKind, long shotIntervalMs, double bulletSpeed,
                      boolean loaded) {
        this(name, damage, ammoKind, shotIntervalMs, bulletSpeed,
                DEFAULT_MAGAZINE_SIZE, DEFAULT_RELOAD_DURATION_MS, loaded);
    }

    protected Firearm(String name, int damage, AmmoPickup.Kind ammoKind, long shotIntervalMs, double bulletSpeed,
                      int magazineSize, long reloadDurationMs, boolean loaded) {
        super(name, damage);
        if (damage < 0 || shotIntervalMs < 0 || !Double.isFinite(bulletSpeed) || bulletSpeed <= 0
                || magazineSize <= 0 || reloadDurationMs < 0) {
            throw new IllegalArgumentException(
                    "Damage, shot/reload intervals must be non-negative; magazine size and bullet speed must be positive.");
        }
        this.ammoKind = ammoKind;
        this.shotIntervalNanos = TimeUnit.MILLISECONDS.toNanos(shotIntervalMs);
        this.bulletSpeed = bulletSpeed;
        this.magazineSize = magazineSize;
        this.reloadDurationNanos = TimeUnit.MILLISECONDS.toNanos(reloadDurationMs);
        this.ammo = loaded ? magazineSize : 0;
    }

    public int getAmmo() {
        return ammo;
    }

    public int getMagazineSize() {
        return magazineSize;
    }

    public AmmoPickup.Kind getAmmoKind() {
        return ammoKind;
    }

    public int getReserveAmmo() {
        return reserveAmmo;
    }

    public int getTotalAmmo() {
        return ammo + reserveAmmo;
    }

    public boolean hasAmmo() {
        return ammo > 0;
    }

    public boolean isReloading() {
        updateReload();
        return reloadEndNanos != 0L;
    }

    public double getReloadProgress() {
        if (!isReloading() || reloadDurationNanos <= 0L) {
            return 0.0;
        }
        long remaining = Math.max(0L, reloadEndNanos - System.nanoTime());
        return Math.max(0.0, Math.min(1.0, 1.0 - remaining / (double) reloadDurationNanos));
    }

    public void updateReload() {
        if (reloadEndNanos == 0L || System.nanoTime() < reloadEndNanos) {
            return;
        }
        int loaded = Math.min(magazineSize - ammo, reserveAmmo);
        ammo += loaded;
        reserveAmmo -= loaded;
        reloadEndNanos = 0L;
    }

    public boolean startReload() {
        updateReload();
        if (reloadEndNanos != 0L || ammo >= magazineSize || reserveAmmo <= 0) {
            return false;
        }
        if (reloadDurationNanos == 0L) {
            int loaded = Math.min(magazineSize - ammo, reserveAmmo);
            ammo += loaded;
            reserveAmmo -= loaded;
        } else {
            reloadEndNanos = System.nanoTime() + reloadDurationNanos;
        }
        SoundService.play(SoundId.WEAPON_SWAP);
        return true;
    }

    public void cancelReload() {
        reloadEndNanos = 0L;
    }

    public int addAmmo(int rounds) {
        if (rounds <= 0) {
            return 0;
        }
        updateReload();
        rounds = Math.min(rounds, Integer.MAX_VALUE - ammo - reserveAmmo);
        int totalAdded = 0;
        if (ammo == 0 && reloadEndNanos == 0L) {
            int toMag = Math.min(rounds, magazineSize);
            ammo += toMag;
            totalAdded += toMag;
            rounds -= toMag;
        }
        reserveAmmo += rounds;
        return totalAdded + rounds;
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
        updateReload();
        if (reloadEndNanos != 0L) {
            return false;
        }
        if (!consumeAmmo()) {
            if (reserveAmmo > 0) {
                startReload();
            } else {
                SoundService.play(SoundId.WEAPON_DRY_FIRE);
            }
            return false;
        }
        SoundService.play(getShotSound());
        spawnProjectiles(attacker, spawnProjectile);
        if (ammo == 0 && reserveAmmo > 0) {
            startReload();
        }
        return true;
    }

    protected double getBulletSpeed() {
        return bulletSpeed;
    }

    protected SoundId getShotSound() {
        return switch (ammoKind) {
            case AK47, SHOTGUN -> SoundId.WEAPON_AK47_SHOT;
            case PISTOL -> SoundId.WEAPON_PISTOL_SHOT;
        };
    }

    protected void spawnProjectiles(Player attacker, Consumer<Projectile> spawnProjectile) {
        spawnProjectile.accept(new Projectile(attacker.getCenterX(), attacker.getCenterY(),
                attacker.getAimX(), attacker.getAimY(), bulletSpeed, getDamage()));
    }
}
