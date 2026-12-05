package model.player;

import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import map.Room;
import model.Combatant;
import model.Enemy;
import model.lighting.LightSource;
import model.weapon.Weapon;

import java.awt.Color;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Player extends Combatant {
    public static final int HURT_ANIMATION_DURATION_MS = 320;
    public static final int DEFAULT_WIDTH = 60;
    public static final int DEFAULT_HEIGHT = 60;
    public static final int MOVEMENT_BOX_X = 15;
    public static final int MOVEMENT_BOX_Y = 20;
    public static final int MOVEMENT_BOX_WIDTH = 30;
    public static final int MOVEMENT_BOX_HEIGHT = 40;

    private static final String DEFAULT_NAME = "Hero";
    private static final int DEFAULT_MAX_HP = 100;
    private static final int DEFAULT_SPEED = 3;
    private static final int DEFAULT_ARMOR = 30;
    public static final double DASH_SPEED_MULTIPLIER = 1.7;
    public static final long DASH_DURATION_MS = 600;
    private static final long DASH_COOLDOWN_MS = 800;

    private final RelativeBox hurtBox = new RelativeBox(0, 0, 35, 60);
    private final RelativeBox movementHitbox = new RelativeBox(
            MOVEMENT_BOX_X, MOVEMENT_BOX_Y, MOVEMENT_BOX_WIDTH, MOVEMENT_BOX_HEIGHT);
    private final List<Weapon> weapons = new ArrayList<>();
    private int armor = DEFAULT_ARMOR;
    private int infection;
    private Weapon currentWeapon;
    private boolean moving;
    private boolean grabbed;
    private boolean stunned;
    private long stunEndTimeNanos;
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
    private double dashDirectionX;
    private double dashDirectionY;
    private double aimX = 1;
    private double aimY;
    private final LightSource flashlight;
    private double targetFlashlightAngle = 0.0;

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

    public static Rectangle createMovementBoundsAtOrigin(double spriteX, double spriteY) {
        return new Rectangle(
                (int) Math.round(spriteX + MOVEMENT_BOX_X),
                (int) Math.round(spriteY + MOVEMENT_BOX_Y),
                MOVEMENT_BOX_WIDTH,
                MOVEMENT_BOX_HEIGHT
        );
    }

    public static Rectangle createMovementBoundsAtCenter(int centerX, int centerY) {
        int spriteLeft = centerX - DEFAULT_WIDTH / 2;
        int spriteTop = centerY - DEFAULT_HEIGHT / 2;
        return new Rectangle(
                spriteLeft + MOVEMENT_BOX_X,
                spriteTop + MOVEMENT_BOX_Y,
                MOVEMENT_BOX_WIDTH,
                MOVEMENT_BOX_HEIGHT
        );
    }

    public Rectangle getMovementBounds() {
        return getMovementBounds(getX(), getY());
    }

    public Rectangle getMovementBoundsAt(double candidateX, double candidateY) {
        return getMovementBounds(candidateX, candidateY);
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
    public Rectangle getMovementBounds(double candidateX, double candidateY) {
        return movementHitbox.getBounds(candidateX, candidateY, getWidth(), facingLeft);
    }

    public List<Weapon> getWeapons() {
        return Collections.unmodifiableList(weapons);
    }

    public List<Weapon> getMutableWeapons() {
        return weapons;
    }

    public Weapon getCurrentWeapon() {
        return currentWeapon;
    }

    public void toggleWeapon() {
        if (weapons.size() < 2) {
            return;
        }
        if (currentWeapon != null) {
            currentWeapon.cancelReload();
        }
        int currentIndex = weapons.indexOf(currentWeapon);
        equip(weapons.get((currentIndex + 1) % weapons.size()));
        stopAttackAnimation();
        SoundService.play(SoundId.WEAPON_SWAP);
    }

    public void resetTransientStates() {
        if (currentWeapon != null) {
            currentWeapon.cancelReload();
        }
        stopAttackAnimation();
        dashEndTime = 0;
        moving = false;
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
        long now = GameClock.millis();
        if (isDead() || isMovementLocked() || (nextDashAvailableTime > 0 && now < nextDashAvailableTime)) {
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
        return !isMovementLocked() && dashEndTime > 0 && GameClock.millis() < dashEndTime;
    }

    public double getDashCooldownProgress() {
        if (nextDashAvailableTime <= 0) {
            return 1.0;
        }
        long remainingMs = Math.max(0, nextDashAvailableTime - GameClock.millis());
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
        attackAnimationStartTime = GameClock.millis();
        attackAnimationEndTime = attackAnimationStartTime + durationMs;
    }

    public long getAttackAnimationStartTime() {
        return attackAnimationStartTime;
    }

    public long getHurtAnimationStartTime() {
        return hurtAnimationStartTime;
    }

    public boolean isAttacking() {
        return attackAnimationEndTime > 0 && GameClock.millis() < attackAnimationEndTime;
    }

    public void stopAttackAnimation() {
        attackAnimationEndTime = 0;
        attackAnimationStartTime = 0;
    }

    public void applyStun(long durationMs) {
        if (durationMs > 0 && !isDead()) {
            long targetEnd = GameClock.nanos() + durationMs * 1_000_000L;
            if (!stunned || targetEnd - stunEndTimeNanos > 0) {
                stunEndTimeNanos = targetEnd;
                stunned = true;
            }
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
        if (stunned && GameClock.nanos() - stunEndTimeNanos >= 0) {
            stunned = false;
        }
        return grabbed || stunned;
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
        if (amount > 0) {
            armor += Math.min(amount, Integer.MAX_VALUE - armor);
        }
    }

    public void startPickupAnimation() {
        pickupAnimationStartTime = GameClock.millis();
    }

    public long getPickupAnimationStartTime() {
        return pickupAnimationStartTime;
    }

    public void startInteractAnimation() {
        interactAnimationStartTime = GameClock.millis();
    }

    public long getInteractAnimationStartTime() {
        return interactAnimationStartTime;
    }

    public boolean isHurt() {
        return hurtAnimationStartTime > 0
                && GameClock.millis() - hurtAnimationStartTime < HURT_ANIMATION_DURATION_MS;
    }

    public void takeDirectDamage(int damage) {
        if (damage > 0 && !isDead()) {
            hurtAnimationStartTime = GameClock.millis();
            super.takeDamage(damage);
            SoundService.play(isDead() ? SoundId.PLAYER_DEATH : SoundId.PLAYER_HURT);
        }
    }

    public void dieSilently() {
        super.takeDamage(getHp());
    }

    public void equip(Weapon weapon) {
        this.currentWeapon = weapon;
    }

    public MovementEffects getMovementEffects() {
        return movementEffects;
    }

    public void requestWeaponAttack() {
        Weapon weapon = currentWeapon;
        if (weapon != null) {
            requestAction(weapon.getAttackCooldownNanos(), (room, spawnProjectile) -> {
                boolean attacked = weapon.tryAttack(this, room, spawnProjectile);
                if (attacked && weapon.usesInteractAnimationOnAttack()) {
                    stopAttackAnimation();
                    startInteractAnimation();
                } else if (attacked) {
                    playAttackAnimation(weapon.getAttackAnimationDurationMs());
                } else {
                    stopAttackAnimation();
                }
                return attacked;
            });
        }
    }

    @Override
    public void takeDamage(int damage) {
        if (damage <= 0 || isDead()) {
            return;
        }
        hurtAnimationStartTime = GameClock.millis();
        int absorbed = Math.min(armor, damage);
        armor -= absorbed;
        int hpDamage = damage - absorbed;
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
