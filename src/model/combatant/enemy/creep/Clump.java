package model.combatant.enemy.creep;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.combatant.Combatant;
import model.combatant.player.Player;

/**
 * Floor 2 & 3 ambush trapper: remains dormant until approached or damaged, then whip-grabs and slows.
 */
public class Clump extends Creep {

    private static final int MAX_HP = 95;
    private static final int BASE_SPEED = 2;
    private static final int DAMAGE = 11;

    private static final double DETECTION_RANGE = 320.0;
    private static final double AMBUSH_RANGE = 190.0;
    private static final double GRAB_RANGE = 85.0;
    private static final double HITBOX_RADIUS = 24.0;

    private static final long GRAB_COOLDOWN_NANOS = 2_600_000_000L;
    private static final long GRAB_SLOW_NANOS = 1_200_000_000L;
    private static final double GRAB_SLOW_MULTIPLIER = 0.45;
    private static final long ATTACK_ANIMATION_MS = 400L;

    private static final int DEATH_FRAME_COUNT = 4;
    private static final int DEATH_FRAME_DURATION_MS = 120;

    private boolean awakened;
    private long nextGrabTimeNanos;
    private long attackAnimationEndMs;
    private long deathAnimationStartMs;
    private boolean moving;

    public Clump() {
        super("Clump", MAX_HP, BASE_SPEED, DAMAGE, DETECTION_RANGE, HITBOX_RADIUS);
        setWidth(58);
        setHeight(58);
    }

    public boolean isAwakened() {
        return awakened;
    }

    @Override
    protected void onEntryGraceActive() {
        moving = false;
    }

    @Override
    protected void updateCreepBehavior(Player player, Room room) {
        if (player == null || player.isDead() || isDead() || isStaggered()) {
            moving = false;
            return;
        }

        moving = false;
        double distance = distanceTo(player);

        if (!awakened) {
            if (distance <= AMBUSH_RANGE) {
                awakened = true;
                SoundService.play(SoundId.ENEMY_CREEP_AGGRO);
            } else {
                return;
            }
        }

        if (!canDetect(player)) {
            return;
        }

        faceToward(player);
        long now = System.nanoTime();

        if (distance <= GRAB_RANGE && now >= nextGrabTimeNanos) {
            attack(player);
            nextGrabTimeNanos = now + GRAB_COOLDOWN_NANOS;
            attackAnimationEndMs = System.currentTimeMillis() + ATTACK_ANIMATION_MS;
            return;
        }

        if (isWithinHitbox(player)) {
            return;
        }

        double oldX = getX();
        double oldY = getY();
        chase(player, room);
        moving = Math.hypot(getX() - oldX, getY() - oldY) > 0.05;
    }

    @Override
    public void attack(Combatant target) {
        if (target instanceof Player player && !isDead() && !player.isDead()) {
            SoundService.play(SoundId.BOSS_SWISH);
            player.takeDamage(getBaseDamage(), this);
            player.getMovementEffects().applySlow(this, GRAB_SLOW_MULTIPLIER, GRAB_SLOW_NANOS);
        }
    }

    @Override
    public void takeDamage(int damage) {
        if (damage <= 0 || isDead()) {
            return;
        }
        super.takeDamage(damage);
        if (!isDead() && !awakened) {
            awakened = true;
            SoundService.play(SoundId.ENEMY_CREEP_AGGRO);
        } else if (isDead()) {
            deathAnimationStartMs = System.currentTimeMillis();
            SoundService.play(SoundId.ENEMY_DEATH);
        }
    }

    @Override
    public String getSpriteKey() {
        return "clump";
    }

    @Override
    public String getAnimState() {
        if (isDead()) {
            if (deathAnimationStartMs == 0) {
                deathAnimationStartMs = System.currentTimeMillis();
            }
            return "death";
        }
        if (isStaggered()) {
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
            case "walk" -> 125;
            case "attack" -> 100;
            case "hurt" -> 90;
            case "death" -> DEATH_FRAME_DURATION_MS;
            default -> 210;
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
}
