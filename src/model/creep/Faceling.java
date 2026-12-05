package model.creep;

import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import map.Room;
import model.Combatant;
import model.player.Player;

/**
 * Escaped Floor 3 humanoid specimen extending {@link Creep} with relentless close-range
 * pursuit, stun strikes, and a 4-frame death sequence.
 */
public final class Faceling extends Creep {
    private static final int MAX_HP = 60;
    private static final int SPEED = 3;
    private static final int DAMAGE = 8;
    private static final double DETECTION_RANGE = 280.0;
    private static final double HITBOX_RADIUS = 24.0;

    private static final long ATTACK_COOLDOWN_NANOS = 1_500_000_000L;
    private static final long STUN_DURATION_MS = 300L;
    private static final long ATTACK_ANIMATION_NANOS = 350_000_000L;

    private static final int DEATH_FRAMES = 4;
    private static final int DEATH_FRAME_DURATION_MS = 110;
    private static final long DEATH_ANIMATION_NANOS = DEATH_FRAMES * 110_000_000L;

    private boolean aggressive;
    private boolean moving;
    private boolean hasAttacked;
    private long lastAttackTime;
    private boolean attackAnimActive;
    private long attackAnimationEndTime;

    public Faceling() {
        super("Faceling", MAX_HP, SPEED, DAMAGE, DETECTION_RANGE, HITBOX_RADIUS);
        setWidth(48);
        setHeight(48);
    }

    @Override
    public void takeDamage(int damage) {
        if (damage <= 0 || isDead()) {
            return;
        }
        super.takeDamage(damage);
        if (!isDead() && !aggressive) {
            aggressive = true;
            SoundService.play(SoundId.ENEMY_CREEP_AGGRO);
        } else if (isDead()) {
            moving = false;
            startDeathAnimation();
            SoundService.play(SoundId.ENEMY_DEATH);
        }
    }

    @Override
    public void updateBehavior(Player player, Room room) {
        if (player == null || player.isDead() || isDead() || isStaggered()) {
            moving = false;
            return;
        }

        moving = false;
        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double distance = Math.hypot(dx, dy);

        if (!aggressive && distance > DETECTION_RANGE) {
            return;
        }

        faceToward(player);
        if (isWithinHitbox(player)) {
            tryAttack(player);
            return;
        }

        if (distance > 0.0) {
            moving = moveAndTrack(dx / distance, dy / distance, room);
        }
    }

    private void tryAttack(Player player) {
        long now = GameClock.nanos();
        if (hasAttacked && now - lastAttackTime < ATTACK_COOLDOWN_NANOS) {
            return;
        }
        attack(player);
        hasAttacked = true;
        lastAttackTime = now;
        attackAnimActive = true;
        attackAnimationEndTime = now + ATTACK_ANIMATION_NANOS;
    }

    @Override
    public void attack(Combatant target) {
        if (target instanceof Player player && dealNormalAttackDamage(player)) {
            player.applyStun(STUN_DURATION_MS);
        }
    }

    @Override
    public String getSpriteKey() {
        return "faceling";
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
        return moving ? "walk" : "idle";
    }

    @Override
    public int getAnimFrameDurationMs(String state) {
        return switch (state) {
            case "walk" -> 100;
            case "attack" -> 90;
            case "hurt" -> 80;
            case "death" -> DEATH_FRAME_DURATION_MS;
            default -> 220;
        };
    }

    @Override
    public int resolveAnimFrameIndex(String state, int frameCount) {
        if ("death".equals(state) && isDeathStarted()) {
            return resolveDeathFrameIndex(frameCount, DEATH_FRAME_DURATION_MS);
        }
        return super.resolveAnimFrameIndex(state, frameCount);
    }

    @Override
    public boolean isRemovable() {
        return isDeathAnimationFinished(DEATH_ANIMATION_NANOS, false);
    }
}
