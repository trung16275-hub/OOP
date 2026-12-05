package model.creep;

import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import map.Room;
import model.player.Player;

public class AttackCreep extends Creep {

    private static final int MAX_HP = 30;
    private static final int SPEED = 3;
    private static final int DAMAGE = 5;

    private static final double DETECTION_RANGE = 250.0;

    private static final long ATTACK_COOLDOWN_NANOS = 1_000_000_000L;
    private static final long ATTACK_ANIMATION_NANOS = 350_000_000L;
    private static final int DEATH_FRAME_DURATION_MS = 150;
    private static final long DEATH_ANIMATION_NANOS = 600_000_000L;

    private boolean hasAttacked;
    private long lastAttackTime;
    private boolean attackAnimActive;
    private long attackAnimationEndTime;
    private boolean moving;

    public AttackCreep() {
        super("AttackCreep", MAX_HP, SPEED, DAMAGE, DETECTION_RANGE, 18);
        setWidth(48);
        setHeight(48);
    }

    @Override
    public void updateBehavior(Player player, Room room) {
        if (player == null || player.isDead() || isDead() || room == null) {
            moving = false;
            return;
        }

        long now = GameClock.nanos();
        if (isStaggered()) {
            moving = false;
            return;
        }

        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double distance = Math.hypot(dx, dy);

        if (distance > DETECTION_RANGE) {
            moving = false;
            return;
        }

        faceToward(player);

        if (isWithinHitbox(player)) {
            moving = false;
            tryBite(player, now);
            return;
        }

        moving = distance > 0 && moveAndTrack(dx / distance, dy / distance, room);
    }

    private void tryBite(Player player, long now) {
        if (hasAttacked && now - lastAttackTime < ATTACK_COOLDOWN_NANOS) {
            return;
        }

        attack(player);
        SoundService.play(SoundId.ENEMY_CREEP_AGGRO);

        hasAttacked = true;
        lastAttackTime = now;
        attackAnimActive = true;
        attackAnimationEndTime = now + ATTACK_ANIMATION_NANOS;
    }

    @Override
    public void takeDamage(int damage) {
        if (damage <= 0 || isDead()) {
            return;
        }

        super.takeDamage(damage);
        if (isDead()) {
            startDeathAnimation();
            moving = false;
            attackAnimActive = false;
            SoundService.play(SoundId.ENEMY_DEATH);
        }
    }

    @Override
    public String getSpriteKey() {
        return "attack_creep";
    }

    @Override
    public String getAnimState() {
        if (isDead()) {
            return "death";
        }
        if (isStaggered()) {
            return "hurt";
        }
        if (attackAnimActive && GameClock.nanos() - attackAnimationEndTime < 0L) {
            return "attack";
        }
        attackAnimActive = false;
        return moving ? "run" : "idle";
    }

    @Override
    public int getAnimFrameDurationMs(String state) {
        return "death".equals(state) ? DEATH_FRAME_DURATION_MS : super.getAnimFrameDurationMs(state);
    }

    @Override
    public int resolveAnimFrameIndex(String state, int frameCount) {
        if ("death".equals(state) && frameCount > 1 && isDeathStarted()) {
            return resolveDeathFrameIndex(frameCount, DEATH_FRAME_DURATION_MS);
        }
        return super.resolveAnimFrameIndex(state, frameCount);
    }

    @Override
    public boolean isRemovable() {
        return isDeathAnimationFinished(DEATH_ANIMATION_NANOS, false);
    }
}
