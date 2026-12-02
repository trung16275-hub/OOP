package model.creep;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.Projectile;
import model.player.Player;

public class Deathmoth extends Creep {

    private static final int MAX_HP = 50;
    private static final int BASE_SPEED = 3;
    private static final int DAMAGE = 8;

    private static final double DETECTION_RANGE = 300.0;
    private static final double HITBOX_RADIUS = 25.0;

    private static final double ATTACK_RANGE = 180.0;
    private static final double MIN_DISTANCE = 100.0;

    private static final long POISON_COOLDOWN = 3_000_000_000L;
    private static final long ATTACK_ANIMATION_DURATION = 500L;

    private static final double PROJECTILE_SPEED = 6.0;
    private static final int PROJECTILE_SIZE = 16;

    private long nextPoisonTime;
    private long attackAnimationEndTime;

    private boolean moving;
    private Projectile pendingProjectile;

    private static final int DEATH_FRAME_COUNT = 4;
    private static final int DEATH_FRAME_DURATION_MS = 120;

    private long deathAnimationStartTime = 0;
    public Deathmoth() {
        super("Deathmoth", MAX_HP, BASE_SPEED, DAMAGE,
                DETECTION_RANGE, HITBOX_RADIUS);

        setWidth(60);
        setHeight(60);
    }

    @Override
    public void updateBehavior(Player player, Room room) {
        if (player == null || player.isDead()
                || isDead() || isStaggered()) {
            moving = false;
            return;
        }

        moving = false;

        if (!canDetect(player)) {
            return;
        }

        faceToward(player);

        double dx = player.getX() + player.getWidth() / 2.0
                - (getX() + getWidth() / 2.0);

        double dy = player.getY() + player.getHeight() / 2.0
                - (getY() + getHeight() / 2.0);

        double distance = Math.hypot(dx, dy);

        // Player quá xa: bay đến gần.
        if (distance > ATTACK_RANGE) {
            double oldX = getX();
            double oldY = getY();

            chase(player, room);

            moving = Math.abs(getX() - oldX) > 0.01
                    || Math.abs(getY() - oldY) > 0.01;

            return;
        }

        // Player quá gần: bay lùi lại.
        if (distance < MIN_DISTANCE && distance > 0.001) {
            double oldX = getX();
            double oldY = getY();

            move(-dx / distance, -dy / distance, room);

            moving = Math.abs(getX() - oldX) > 0.01
                    || Math.abs(getY() - oldY) > 0.01;

            return;
        }

        // Đủ khoảng cách: đứng lại và phun bụi độc.
        tryPoisonAttack(player);
    }

    private void tryPoisonAttack(Player player) {
        long now = System.nanoTime();

        if (now < nextPoisonTime || pendingProjectile != null) {
            return;
        }

        double startX = getX() + getWidth() / 2.0;
        double startY = getY() + getHeight() / 2.0;

        double targetX = player.getX() + player.getWidth() / 2.0;
        double targetY = player.getY() + player.getHeight() / 2.0;

        double dx = targetX - startX;
        double dy = targetY - startY;

        if (Math.hypot(dx, dy) < 0.001) {
            return;
        }

        pendingProjectile = new Projectile(
                startX,
                startY,
                dx,
                dy,
                PROJECTILE_SPEED,
                getBaseDamage(),
                PROJECTILE_SIZE,
                Projectile.Kind.POISON
        );

        nextPoisonTime = now + POISON_COOLDOWN;
        SoundService.play(SoundId.ENEMY_ACID_SPIT);

        attackAnimationEndTime =
                System.currentTimeMillis()
                        + ATTACK_ANIMATION_DURATION;
    }

    // GamePanel lấy viên đạn độc sau khi Deathmoth bắn.
    public Projectile consumePendingProjectile() {
        Projectile projectile = pendingProjectile;
        pendingProjectile = null;
        return projectile;
    }

    @Override
    public void takeDamage(int damage) {
        if (damage <= 0 || isDead()) {
            return;
        }
        super.takeDamage(damage);
        if (isDead()) {
            SoundService.play(SoundId.ENEMY_DEATH);
        }
    }

    @Override
    public String getSpriteKey() {
        return "deathmoth";
    }

  @Override
public String getAnimState() {
    long now = System.currentTimeMillis();

    if (isDead()) {
        if (deathAnimationStartTime == 0) {
            deathAnimationStartTime = now;
        }
        return "death";
    }

    if (isStaggered()) {
        return "hurt";
    }

    if (now < attackAnimationEndTime) {
        return "attack";
    }

    if (moving) {
        return "walk";
    }

    return "idle";
}
@Override
public int resolveAnimFrameIndex(String state, int frameCount) {
    if ("death".equals(state)) {
        if (deathAnimationStartTime == 0) {
            deathAnimationStartTime = System.currentTimeMillis();
        }

        int duration = DEATH_FRAME_DURATION_MS;

        int frame = (int) (
                (System.currentTimeMillis() - deathAnimationStartTime)
                        / duration
        );

        return Math.min(frame, frameCount - 1);
    }

    return super.resolveAnimFrameIndex(state, frameCount);
}

@Override
public boolean isRemovable() {
    if (!isDead()) {
        return false;
    }

    if (deathAnimationStartTime == 0) {
        deathAnimationStartTime = System.currentTimeMillis();
    }

    long elapsed = System.currentTimeMillis() - deathAnimationStartTime;

    return elapsed >= (long) DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_MS;
}
  @Override
public int getAnimFrameDurationMs(String state) {
    switch (state) {
        case "idle":
            return 180;
        case "walk":
            return 100;
        case "attack":
            return 90;
        case "hurt":
            return 100;
        case "death":
            return DEATH_FRAME_DURATION_MS;
        default:
            return 100;
    }
}
}