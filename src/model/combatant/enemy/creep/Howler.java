package model.combatant.enemy.creep;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.combatant.Combatant;
import model.pickup.AmmoPickup;
import model.pickup.BandagePickup;
import model.pickup.Pickup;
import model.pickup.WeaponPickup;
import model.combatant.player.Player;
import model.weapon.AlmondWater;

import java.awt.Point;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Floor 1 glass-cannon corridor sprinter: screeches on first sight, then weaves rapidly toward the player.
 */
public class Howler extends Creep {

    private static final int MAX_HP = 30;
    private static final int BASE_SPEED = 2;
    private static final int DAMAGE = 6;

    private static final double DETECTION_RANGE = 340.0;
    private static final double HITBOX_RADIUS = 22.0;

    private static final long SCREECH_WINDUP_NANOS = 350_000_000L;
    private static final long ATTACK_COOLDOWN_NANOS = 1_100_000_000L;
    private static final long ATTACK_ANIMATION_MS = 320L;
    private static final double SPRINT_SPEED_MULTIPLIER = 1.5;
    private static final double ZIGZAG_AMPLITUDE = 0.45;
    private static final double ZIGZAG_FREQUENCY = 12.0;

    private static final int DEATH_FRAME_COUNT = 4;
    private static final int DEATH_FRAME_DURATION_MS = 110;
    private static final double AMMO_DROP_CHANCE = 0.40;
    private static final double BANDAGE_DROP_CHANCE = 0.25;
    private static final double ALMOND_WATER_DROP_CHANCE = 0.15;
    private static final int MIN_AMMO_DROP = 10;
    private static final int MAX_AMMO_DROP = 15;

    private final boolean keyAmbush;
    private boolean darknessStunned;
    private boolean alerted;
    private long screechEndTimeNanos;
    private long sprintStartTimeNanos;
    private long nextAttackTimeNanos;
    private long attackAnimationEndMs;
    private long deathAnimationStartMs;
    private boolean moving;

    public Howler() {
        this(false);
    }

    public Howler(boolean keyAmbush) {
        super("Howler", MAX_HP, BASE_SPEED, DAMAGE, DETECTION_RANGE, HITBOX_RADIUS);
        this.keyAmbush = keyAmbush;
        setWidth(56);
        setHeight(64);
    }

    public boolean isKeyAmbush() {
        return keyAmbush;
    }

    @Override
    public void setAmbushSuppressed(boolean suppressed) {
        darknessStunned = keyAmbush && suppressed;
    }

    @Override
    public boolean isVisiblyStunned() {
        return super.isVisiblyStunned() || (darknessStunned && !isDead());
    }

    @Override
    protected void onEntryGraceActive() {
        moving = false;
    }

    @Override
    protected void updateCreepBehavior(Player player, Room room) {
        if (player == null || player.isDead() || isDead() || isStaggered() || darknessStunned) {
            moving = false;
            return;
        }

        moving = false;
        if (!alerted && !keyAmbush && !canDetect(player)) {
            return;
        }

        long now = System.nanoTime();
        faceToward(player);

        if (!alerted) {
            alerted = true;
            screechEndTimeNanos = now + SCREECH_WINDUP_NANOS;
            sprintStartTimeNanos = screechEndTimeNanos;
            SoundService.play(SoundId.ENEMY_CREEP_AGGRO);
            return;
        }

        if (now < screechEndTimeNanos) {
            return;
        }

        if (isWithinHitbox(player)) {
            if (now >= nextAttackTimeNanos) {
                attack(player);
                nextAttackTimeNanos = now + ATTACK_COOLDOWN_NANOS;
                attackAnimationEndMs = System.currentTimeMillis() + ATTACK_ANIMATION_MS;
            }
            return;
        }

        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double distance = Math.hypot(dx, dy);
        if (distance <= 1.0) {
            return;
        }

        double dirX = dx / distance;
        double dirY = dy / distance;
        double elapsedSec = Math.max(0.0, (now - sprintStartTimeNanos) / 1_000_000_000.0);
        double weave = Math.sin(elapsedSec * ZIGZAG_FREQUENCY) * ZIGZAG_AMPLITUDE;
        double moveX = (dirX - dirY * weave) * SPRINT_SPEED_MULTIPLIER;
        double moveY = (dirY + dirX * weave) * SPRINT_SPEED_MULTIPLIER;

        double oldX = getX();
        double oldY = getY();
        moveWithSteering(moveX, moveY, room);
        if (Math.hypot(getX() - oldX, getY() - oldY) < 0.2) {
            moveWithSteering(dirX * SPRINT_SPEED_MULTIPLIER, dirY * SPRINT_SPEED_MULTIPLIER, room);
        }
        moving = Math.hypot(getX() - oldX, getY() - oldY) > 0.05;
    }

    @Override
    public void attack(Combatant target) {
        if (target instanceof Player player) {
            dealNormalAttackDamage(player);
        }
    }

    @Override
    public void takeDamage(int damage) {
        if (damage <= 0 || isDead()) {
            return;
        }
        super.takeDamage(damage);
        if (!isDead() && !alerted) {
            alerted = true;
            screechEndTimeNanos = System.nanoTime() + SCREECH_WINDUP_NANOS;
            sprintStartTimeNanos = screechEndTimeNanos;
            SoundService.play(SoundId.ENEMY_CREEP_AGGRO);
        } else if (isDead()) {
            deathAnimationStartMs = System.currentTimeMillis();
            SoundService.play(SoundId.ENEMY_DEATH);
        }
    }

    @Override
    public String getSpriteKey() {
        return "howler";
    }

    @Override
    public String getAnimState() {
        if (isDead()) {
            if (deathAnimationStartMs == 0) {
                deathAnimationStartMs = System.currentTimeMillis();
            }
            return "death";
        }
        if (isStaggered() || darknessStunned) {
            return "hurt";
        }
        if (System.currentTimeMillis() < attackAnimationEndMs) {
            return "attack";
        }
        if (moving) {
            return "walk";
        }
        return "idle";
    }

    @Override
    public int getAnimFrameDurationMs(String state) {
        return switch (state) {
            case "walk" -> 75;
            case "attack" -> 80;
            case "hurt" -> 80;
            case "death" -> DEATH_FRAME_DURATION_MS;
            default -> 160;
        };
    }

    @Override
    public int resolveAnimFrameIndex(String state, int frameCount) {
        if ("death".equals(state) && frameCount > 1) {
            if (deathAnimationStartMs == 0) {
                deathAnimationStartMs = System.currentTimeMillis();
            }
            int frame = (int) ((System.currentTimeMillis() - deathAnimationStartMs) / DEATH_FRAME_DURATION_MS);
            return Math.min(frame, frameCount - 1);
        }
        return super.resolveAnimFrameIndex(state, frameCount);
    }

    @Override
    public boolean isRemovable() {
        if (!isDead()) {
            return false;
        }
        if (deathAnimationStartMs == 0) {
            deathAnimationStartMs = System.currentTimeMillis();
        }
        return System.currentTimeMillis() - deathAnimationStartMs >= (long) DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_MS;
    }

    @Override
    public List<Pickup> createDeathDrops(Room room) {
        return createDeathDrops(room, ThreadLocalRandom.current());
    }

    List<Pickup> createDeathDrops(Room room, Random rng) {
        double roll = rng.nextDouble();
        double bandageCutoff = AMMO_DROP_CHANCE + BANDAGE_DROP_CHANCE;
        if (roll >= bandageCutoff + ALMOND_WATER_DROP_CHANCE) {
            return List.of();
        }
        int dropHeight = roll < bandageCutoff ? 30 : 32;
        Point spot = room != null
                ? room.findDropPosition(getCenterX(), getCenterY(), 32, dropHeight, false)
                : new Point((int) Math.round(getCenterX() - 16), (int) Math.round(getCenterY() - dropHeight / 2.0));
        if (roll < AMMO_DROP_CHANCE) {
            int rounds = MIN_AMMO_DROP + rng.nextInt(MAX_AMMO_DROP - MIN_AMMO_DROP + 1);
            return List.of(new AmmoPickup(spot.x, spot.y, rounds, AmmoPickup.Kind.PISTOL));
        }
        if (roll < bandageCutoff) {
            return List.of(new BandagePickup(spot.x, spot.y));
        }
        if (room != null && room.getRoomType() == Room.RoomType.BOSS) {
            return List.of();
        }
        return List.of(new WeaponPickup(spot.x, spot.y, AlmondWater.SPRITE_PATH, new AlmondWater(1)));
    }
}
