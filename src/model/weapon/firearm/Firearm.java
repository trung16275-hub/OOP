package model.weapon.firearm;

import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import java.util.function.Consumer;
import java.util.concurrent.TimeUnit;
import map.Room;
import model.Projectile;
import model.player.Player;
import model.weapon.AmmoKind;
import model.weapon.Weapon;

public abstract class Firearm extends Weapon {
    private static final long DRY_FIRE_COOLDOWN_NANOS = 350_000_000L;

    private final AmmoKind ammoKind;
    private final long shotIntervalNanos;
    private final double bulletSpeed;
    private final int magazineSize;
    private final long reloadDurationNanos;
    private int ammo;
    private int reserveAmmo;
    private long reloadEndNanos;
    private boolean hasDryFired;
    private long lastDryFireNanos;

    protected Firearm(String name, int damage, AmmoKind ammoKind, long shotIntervalMs, double bulletSpeed,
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

    public int getReserveAmmo() {
        return reserveAmmo;
    }

    public int getTotalAmmo() {
        return ammo + reserveAmmo;
    }

    public boolean hasAmmo() {
        return ammo > 0;
    }

    @Override
    public String getAmmoHudText() {
        return ammo + " / " + reserveAmmo;
    }

    @Override
    public boolean isReloading() {
        updateReload();
        return reloadEndNanos != 0L;
    }

    @Override
    public double getReloadProgress() {
        if (!isReloading() || reloadDurationNanos <= 0L) {
            return 0.0;
        }
        long remaining = Math.max(0L, reloadEndNanos - GameClock.nanos());
        return Math.max(0.0, Math.min(1.0, 1.0 - remaining / (double) reloadDurationNanos));
    }

    public void updateReload() {
        if (reloadEndNanos == 0L || GameClock.nanos() < reloadEndNanos) {
            return;
        }
        int loaded = Math.min(magazineSize - ammo, reserveAmmo);
        ammo += loaded;
        reserveAmmo -= loaded;
        reloadEndNanos = 0L;
    }

    @Override
    public void update() {
        updateReload();
    }

    @Override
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
            reloadEndNanos = GameClock.nanos() + reloadDurationNanos;
        }
        SoundService.play(SoundId.WEAPON_RELOAD);
        return true;
    }

    @Override
    public void cancelReload() {
        reloadEndNanos = 0L;
    }

    @Override
    public boolean tryStack(Weapon incoming) {
        if (incoming == this || incoming.getClass() != getClass()) {
            return false;
        }
        int rounds = ((Firearm) incoming).getTotalAmmo();
        if (rounds > 0) {
            addAmmo(rounds);
        }
        return true;
    }

    public AmmoKind getAmmoKind() {
        return ammoKind;
    }

    public int addAmmo(int rounds) {
        if (rounds <= 0) {
            return 0;
        }
        updateReload();
        int toReserve = Math.min(rounds, Integer.MAX_VALUE - reserveAmmo);
        reserveAmmo += toReserve;
        return toReserve;
    }

    @Override
    public int addAmmo(AmmoKind kind, int rounds) {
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
                long now = GameClock.nanos();
                if (!hasDryFired || now - lastDryFireNanos >= DRY_FIRE_COOLDOWN_NANOS) {
                    SoundService.play(SoundId.WEAPON_DRY_FIRE);
                    hasDryFired = true;
                    lastDryFireNanos = now;
                }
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
        return ammoKind.getShotSound();
    }

    protected void spawnProjectiles(Player attacker, Consumer<Projectile> spawnProjectile) {
        spawnProjectile.accept(new Projectile(attacker.getCenterX(), attacker.getCenterY(),
                attacker.getAimX(), attacker.getAimY(), bulletSpeed, getDamage()));
    }
}
