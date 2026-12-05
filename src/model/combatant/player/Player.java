package model.combatant.player;

import audio.SoundId;
import audio.SoundService;
import map.Room;

import model.combatant.Combatant;
import model.combatant.enemy.Enemy;
import model.combatant.Projectile;
import model.pickup.AmmoPickup;
import model.weapon.Weapon;
import model.weapon.AlmondWater;
import model.weapon.firearm.Firearm;
import screens.lighting.LightSource;

import java.awt.Color;
import java.awt.Rectangle;
import java.util.EnumMap;
import java.util.function.Consumer;

public class Player extends Combatant {
    public static final int HURT_ANIMATION_DURATION_MS = 320;
    private static final String DEFAULT_NAME = "Hero";
    private static final int DEFAULT_MAX_HP = 100;
    private static final int DEFAULT_SPEED = 3;
    private static final int DEFAULT_ARMOR = 30;
    public static final int MAX_ARMOR = 100;
    private static final int DEFAULT_WIDTH = 60;
    private static final int DEFAULT_HEIGHT = 60;
    public static final double DASH_SPEED_MULTIPLIER = 2.6;
    public static final long DASH_DURATION_MS = 360;
    private static final long DASH_COOLDOWN_MS = 800;
    public static final long INVULNERABILITY_DURATION_MS = 500;

    private final HurtBox hurtBox = new HurtBox(13, 6, 34, 50);
    private final MovementHitbox movementHitbox = new MovementHitbox(15, 20, 30, 40);
    private int armor = DEFAULT_ARMOR;
    private int infection;
    private Weapon currentWeapon;
    private final EnumMap<AmmoPickup.Kind, Integer> ammoStash = new EnumMap<>(AmmoPickup.Kind.class);
    private boolean moving;
    private boolean grabbed;
    private long stunEndTimeNanos;
    private long invulnerableUntilNanos;
    private long damageReductionUntilNanos;
    private double damageReductionMultiplier = 1.0;
    private final MovementEffects movementEffects = new MovementEffects();
    private boolean facingLeft;
    private long attackAnimationStartTime;
    private long hurtAnimationStartTime;
    private long pickupAnimationStartTime;
    private long interactAnimationStartTime;
    private long attackAnimationEndTime;
    private long dashStartTime;
    private long dashEndTime;
    private long nextDashAvailableTime;
    private long nextAlmondWaterThrowNanos;
    private long nextAcidDamageNanos;
    private double dashDirectionX;
    private double dashDirectionY;
    private double aimX = 1;
    private double aimY;
    private final LightSource flashlight;
    private double targetFlashlightAngle = 10.0;

    public Player() {
        this(DEFAULT_NAME, DEFAULT_MAX_HP, DEFAULT_SPEED);
    }

    public int getInfection() {
        return infection;
    }

    public void changeInfection(int amount) {
        infection = Math.max(0, Math.min(100, infection + amount));
    }

    public Player(String name, int maxHp, int speed) {
        super(name, maxHp, speed);
        setWidth(DEFAULT_WIDTH);
        setHeight(DEFAULT_HEIGHT);
        this.flashlight = new LightSource(
                LightSource.Type.FLASHLIGHT,
                getCenterX(),
                getCenterY(),
                360f,
                new Color(255, 246, 205),
                0.95f,
                false,
                targetFlashlightAngle
        );
    }

    public Rectangle getHurtBounds() {
        return hurtBox.getBounds(getX(), getY(), getWidth(), facingLeft);
    }

    public Rectangle getMovementBounds() {
        return getMovementBounds(getX(), getY());
    }

    public boolean intersectsHurtBox(Combatant attacker) {
        if (attacker == null || attacker == this) {
            return false;
        }
        if (attacker instanceof Enemy enemy) {
            return enemy.isWithinHitbox(this);
        }
        return getHurtBounds().intersects(
            new Rectangle(
                        (int) Math.floor(attacker.getX()),
                        (int) Math.floor(attacker.getY()),
                        attacker.getWidth(),
                        attacker.getHeight()));
    }

    @Override
    protected Rectangle getMovementBounds(double candidateX, double candidateY) {
        return movementHitbox.getBounds(candidateX, candidateY, getWidth(), facingLeft);
    }

    public Weapon getCurrentWeapon() {
        return currentWeapon;
    }

    public boolean isMoving() {
        return moving;
    }

    public void setMoving(boolean moving) {
        this.moving = moving;
    }

    public boolean isFacingLeft() {
        return facingLeft;
    }

    public void setFacingLeft(boolean facingLeft) {
        this.facingLeft = facingLeft;
    }

    public double getAimX() {
        return aimX;
    }

    public double getAimY() {
        return aimY;
    }

    public LightSource getFlashlight() {
        return flashlight;
    }

    public double getTargetFlashlightAngle() {
        return targetFlashlightAngle;
    }

    public void setFlashlightDirection(double directionX, double directionY) {
        double length = Math.hypot(directionX, directionY);
        if (length == 0 || !Double.isFinite(length)) {
            return;
        }
        targetFlashlightAngle = Math.atan2(directionY, directionX);
    }

    public void syncFlashlightPosition() {
        flashlight.setPosition(getCenterX(), getCenterY());
    }

    public void setAimDirection(double directionX, double directionY) {
        double length = Math.hypot(directionX, directionY);
        if (length == 0 || !Double.isFinite(length)) {
            return;
        }
        aimX = directionX / length;
        aimY = directionY / length;
        if (directionX != 0) {
            facingLeft = directionX < 0;
        }
    }

    public boolean startDash(double directionX, double directionY) {
        long now = System.currentTimeMillis();
        if (isDead() || isMovementLocked() || now < nextDashAvailableTime) {
            return false;
        }

        if (directionX == 0 && directionY == 0) {
            directionX = aimX;
            directionY = aimY;
        }
        double length = Math.hypot(directionX, directionY);
        if (length == 0 || !Double.isFinite(length)) {
            return false;
        }

        dashDirectionX = directionX / length;
        dashDirectionY = directionY / length;
        dashStartTime = now;
        dashEndTime = now + DASH_DURATION_MS;
        nextDashAvailableTime = now + DASH_COOLDOWN_MS;
        stopAttackAnimation();
        if (dashDirectionX != 0) {
            facingLeft = dashDirectionX < 0;
        }
        SoundService.play(SoundId.PLAYER_DASH);
        return true;
    }

    public boolean isDashing() {
        return !isMovementLocked() && System.currentTimeMillis() < dashEndTime;
    }

    public boolean isInvulnerable() {
        return !isDead() && (isDashing() || System.nanoTime() < invulnerableUntilNanos);
    }

    @Override
    public boolean ignoresCombatantCollision() {
        return isDashing();
    }

    public void applyDamageReductionBuff(double multiplier, long durationNanos) {
        if (isDead() || durationNanos <= 0 || !(multiplier > 0.0 && multiplier <= 1.0)) {
            return;
        }
        long now = System.nanoTime();
        if (hasDamageReductionBuff()) {
            damageReductionMultiplier = Math.min(damageReductionMultiplier, multiplier);
        } else {
            damageReductionMultiplier = multiplier;
        }
        damageReductionUntilNanos = Math.max(damageReductionUntilNanos, now + durationNanos);
    }

    public boolean hasDamageReductionBuff() {
        return !isDead() && System.nanoTime() < damageReductionUntilNanos;
    }

    public int getDamageReductionRemainingSeconds() {
        if (!hasDamageReductionBuff()) {
            return 0;
        }
        long remainingNanos = Math.max(0L, damageReductionUntilNanos - System.nanoTime());
        return (int) Math.ceil(remainingNanos / 1_000_000_000.0);
    }

    public double getDamageTakenMultiplier() {
        return hasDamageReductionBuff() ? damageReductionMultiplier : 1.0;
    }

    public double getDashCooldownProgress() {
        long remainingMs = Math.max(0, nextDashAvailableTime - System.currentTimeMillis());
        return Math.max(0.0, Math.min(1.0, 1.0 - remainingMs / (double) DASH_COOLDOWN_MS));
    }

    public long getDashStartTime() {
        return dashStartTime;
    }

    public double getDashDirectionX() {
        return dashDirectionX;
    }

    public double getDashDirectionY() {
        return dashDirectionY;
    }

    public void playAttackAnimation(int durationMs) {
        attackAnimationStartTime = System.currentTimeMillis();
        attackAnimationEndTime = attackAnimationStartTime + durationMs;
    }

    public long getAttackAnimationStartTime() {
        return attackAnimationStartTime;
    }

    public long getHurtAnimationStartTime() {
        return hurtAnimationStartTime;
    }

    public boolean isAttacking() {
        return System.currentTimeMillis() < attackAnimationEndTime;
    }

    public void stopAttackAnimation() {
        attackAnimationEndTime = 0;
        attackAnimationStartTime = 0;
    }

    public void applyStun(long durationMs) {
        if (durationMs > 0 && !isDead()) {
            stunEndTimeNanos = Math.max(stunEndTimeNanos, System.nanoTime() + durationMs * 1_000_000L);
            dashEndTime = 0;
            stopAttackAnimation();
            SoundService.play(SoundId.PLAYER_STUN);
        }
    }

    public void updateMovement(double moveX, double moveY, Room room) {
        if (isMovementLocked()) {
            move(0, 0, room);
        } else if (isDashing()) {
            move(getDashDirectionX() * DASH_SPEED_MULTIPLIER,
                    getDashDirectionY() * DASH_SPEED_MULTIPLIER, room);
        } else {
            double multiplier = movementEffects.getSpeedMultiplier();
            move(moveX * multiplier, moveY * multiplier, room);
        }
    }

    public boolean isMovementLocked() {
        return grabbed || System.nanoTime() < stunEndTimeNanos;
    }

    public boolean isGrabbed() {
        return grabbed;
    }

    public void setGrabbed(boolean grabbed) {
        this.grabbed = grabbed;
        if (grabbed) {
            dashEndTime = 0;
            stopAttackAnimation();
        }
    }

    public int getArmor() {
        return armor;
    }

    public void addArmor(int amount) {
        if (amount > 0 && armor < MAX_ARMOR) {
            armor = Math.min(MAX_ARMOR, armor + amount);
        }
    }

    public void startPickupAnimation() {
        pickupAnimationStartTime = System.currentTimeMillis();
    }

    public long getPickupAnimationStartTime() {
        return pickupAnimationStartTime;
    }

    public void startInteractAnimation() {
        interactAnimationStartTime = System.currentTimeMillis();
    }

    public long getInteractAnimationStartTime() {
        return interactAnimationStartTime;
    }

    public boolean isHurt() {
        return System.currentTimeMillis() - hurtAnimationStartTime < HURT_ANIMATION_DURATION_MS;
    }

    public void takeDirectDamage(int damage) {
        if (damage > 0 && !isDead()) {
            hurtAnimationStartTime = System.currentTimeMillis();
            super.takeDamage(damage);
            SoundService.play(isDead() ? SoundId.PLAYER_DEATH : SoundId.PLAYER_HURT);
        }
    }

    public void dieSilently() {
        super.takeDamage(getHp());
    }

    public void equip(Weapon weapon) {
        this.currentWeapon = weapon;
        if (weapon != null) {
            System.out.println("Đã trang bị: " + weapon.getName());
        }
    }

    public MovementEffects getMovementEffects() {
        return movementEffects;
    }

    public boolean tryConsumeAcidDamageCooldown(long intervalNanos) {
        long now = System.nanoTime();
        if (nextAcidDamageNanos != 0 && now - nextAcidDamageNanos < 0) {
            return false;
        }
        nextAcidDamageNanos = now + intervalNanos;
        return true;
    }

    public int stashAmmo(AmmoPickup.Kind kind, int rounds) {
        if (rounds <= 0) return 0;
        int stored = ammoStash.getOrDefault(kind, 0);
        int added = Math.min(rounds, Integer.MAX_VALUE - stored);
        ammoStash.put(kind, stored + added);
        return added;
    }

    public void transferStashedAmmo(Firearm firearm) {
        AmmoPickup.Kind kind = firearm.getAmmoKind();
        int stored = ammoStash.getOrDefault(kind, 0);
        int remaining = stored - firearm.addAmmo(stored);
        if (remaining == 0) {
            ammoStash.remove(kind);
        } else {
            ammoStash.put(kind, remaining);
        }
    }

    public void requestWeaponAttack() {
        Weapon weapon = currentWeapon;
        if (weapon != null) {
            requestAction(weapon.getAttackCooldownNanos(), (room, spawnProjectile) -> {
                boolean attacked = weapon.tryAttack(this, room, spawnProjectile);
                if (attacked && weapon instanceof AlmondWater) {
                    stopAttackAnimation();
                    startInteractAnimation();
                } else if (attacked) {
                    playAttackAnimation(320);
                } else {
                    stopAttackAnimation();
                }
                return attacked;
            });
        }
    }

    public boolean throwAlmondWater(AlmondWater water, Room room, Consumer<Projectile> spawnProjectile) {
        if (isDead() || isDashing() || (isMovementLocked() && !isGrabbed())) {
            return false;
        }
        long now = System.nanoTime();
        if ((nextAlmondWaterThrowNanos != 0 && now - nextAlmondWaterThrowNanos < 0)
                || !water.tryAttack(this, room, spawnProjectile)) {
            return false;
        }
        nextAlmondWaterThrowNanos = now + water.getAttackCooldownNanos();
        stopAttackAnimation();
        startInteractAnimation();
        return true;
    }

    @Override
    public void attack(Combatant target) {
        if (currentWeapon != null && target != null && currentWeapon.consumeAmmo()) {
        target.takeDamage(currentWeapon.getDamage(), this);
        }
    }

    @Override
    public void takeDamage(int damage) {
        if (damage <= 0 || isDead() || isInvulnerable()) {
            return;
        }
        int mitigatedDamage = hasDamageReductionBuff()
                ? Math.max(1, (int) Math.round(damage * damageReductionMultiplier))
                : damage;
        hurtAnimationStartTime = System.currentTimeMillis();
        invulnerableUntilNanos = System.nanoTime() + INVULNERABILITY_DURATION_MS * 1_000_000L;
        int absorbed = Math.min(armor, mitigatedDamage);
        armor -= absorbed;
        int hpDamage = mitigatedDamage - absorbed;
        super.takeDamage(hpDamage);
        if (isDead()) {
            SoundService.play(SoundId.PLAYER_DEATH);
        } else if (absorbed > 0 && hpDamage == 0) {
            SoundService.play(SoundId.PLAYER_ARMOR_HIT);
        } else {
            if (absorbed > 0) {
                SoundService.play(SoundId.PLAYER_ARMOR_HIT, 0.7f);
            }
            SoundService.play(SoundId.PLAYER_HURT);
        }
    }
}
