
package model.creep;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.player.Player;

public class AttackCreep extends Creep {

    private static final int MAX_HP = 30;
    private static final int SPEED = 3;
    private static final int DAMAGE = 5;

    private static final double DETECTION_RANGE = 250.0;

    private static final long ATTACK_COOLDOWN_NANOS = 1_000_000_000L;
    private static final long ATTACK_ANIMATION_NANOS = 350_000_000L;
    private static final long DEATH_ANIMATION_NANOS = 600_000_000L;

    private long nextAttackTime = 0L;
    private long attackAnimationEndTime = 0L;
    private long deathAnimationEndTime = 0L;

    private boolean moving = false;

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

        long now = System.nanoTime();

        if (isStaggered()) {
            moving = false;
            return;
        }

        double dx = (player.getX() + player.getWidth() / 2.0)
                - (getX() + getWidth() / 2.0);
        double dy = (player.getY() + player.getHeight() / 2.0)
                - (getY() + getHeight() / 2.0);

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

        if (distance > 0) {
            double dirX = dx / distance;
            double dirY = dy / distance;

            double oldX = getX();
            double oldY = getY();

            move(dirX, dirY, room);

            moving = Math.abs(getX() - oldX) > 0.01
                    || Math.abs(getY() - oldY) > 0.01;
        } else {
            moving = false;
        }
    }

    private void tryBite(Player player, long now) {
        if (now < nextAttackTime) {
            return;
        }

        attack(player);
        SoundService.play(SoundId.ENEMY_CREEP_AGGRO);

        nextAttackTime = now + ATTACK_COOLDOWN_NANOS;
        attackAnimationEndTime = now + ATTACK_ANIMATION_NANOS;
    }

   @Override
public void takeDamage(int damage) {
    if (damage <= 0 || isDead()) {
        return;
    }

    super.takeDamage(damage);

    if (isDead()) {
        deathAnimationEndTime = System.nanoTime() + DEATH_ANIMATION_NANOS;

        moving = false;
        attackAnimationEndTime = 0L;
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

        long now = System.nanoTime();

        if (isStaggered()) {
            return "hurt";
        }

        if (now < attackAnimationEndTime) {
            return "attack";
        }

        return moving ? "run" : "idle";
    }

       // Kiß╗âm tra hoß║ít ß║únh chß║┐t c├▓n ─æang ph├ít hay kh├┤ng
    public boolean isPlayingDeathAnimation() {
    return isDead()
            && deathAnimationEndTime > 0L
            && System.nanoTime() < deathAnimationEndTime;
    }
@Override
public boolean isRemovable() {
    return isDead() && !isPlayingDeathAnimation();
}
}
