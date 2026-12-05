package model.creep;

import audio.SoundId;
import audio.SoundService;
import game.GameClock;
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

    private static final int DEATH_FRAME_COUNT = 4;
    private static final int DEATH_FRAME_DURATION_MS = 120;
    private static final long DEATH_ANIMATION_NANOS = (long) DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_MS * 1_000_000L;

    private long attackAnimationEndTime;
    private boolean moving;

    public Deathmoth() {
        super("Deathmoth", MAX_HP, BASE_SPEED, DAMAGE, DETECTION_RANGE, HITBOX_RADIUS);
        setWidth(60);
        setHeight(60);
    }

    @Override
    public void updateBehavior(Player player, Room room) {
        if (player == null || player.isDead() || isDead() || isStaggered()) {
            moving = false;
            return;
        }

        moving = false;
        if (!canDetect(player)) {
            return;
        }

        faceToward(player);

        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double distance = Math.hypot(dx, dy);

        if (distance > ATTACK_RANGE) {
            moving = chaseAndTrack(player, room);
            return;
        }

        if (distance < MIN_DISTANCE && distance > 0.001) {
            double retreatX = -dx / distance;
            double retreatY = -dy / distance;
            moving = moveAndTrack(retreatX, retreatY, room)
                    || moveAndTrack(-retreatY, retreatX, room)
                    || moveAndTrack(retreatY, -retreatX, room);
        }

        tryPoisonAttack(player);
    }

    private void tryPoisonAttack(Player player) {
        requestAction(POISON_COOLDOWN, (currentRoom, spawnProjectile) -> {
            if (spawnProjectile == null || player == null || player.isDead()) {
                return false;
            }
            double startX = getCenterX();
            double startY = getCenterY();
            double dx = player.getCenterX() - startX;
            double dy = player.getCenterY() - startY;
            if (Math.hypot(dx, dy) < 0.001) {
                return false;
            }

            spawnProjectile.accept(new Projectile(
                    startX,
                    startY,
                    dx,
                    dy,
                    PROJECTILE_SPEED,
                    getBaseDamage(),
                    PROJECTILE_SIZE,
                    Projectile.Kind.POISON
            ));
            SoundService.play(SoundId.ENEMY_ACID_SPIT);
            attackAnimationEndTime = GameClock.millis() + ATTACK_ANIMATION_DURATION;
            return true;
        });
    }

    @Override
    public void takeDamage(int damage) {
        if (damage <= 0 || isDead()) {
            return;
        }
        super.takeDamage(damage);
        if (isDead()) {
            startDeathAnimation();
            SoundService.play(SoundId.ENEMY_DEATH);
        }
    }

    @Override
    public String getSpriteKey() {
        return "deathmoth";
    }

    @Override
    public String getAnimState() {
        if (isDead()) {
            startDeathAnimation();
            return "death";
        }
        if (isStaggered()) {
            return "hurt";
        }
        if (attackAnimationEndTime > 0 && GameClock.millis() < attackAnimationEndTime) {
            return "attack";
        }
        return moving ? "walk" : "idle";
    }

    @Override
    public int resolveAnimFrameIndex(String state, int frameCount) {
        if ("death".equals(state)) {
            return resolveDeathFrameIndex(frameCount, DEATH_FRAME_DURATION_MS);
        }
        return super.resolveAnimFrameIndex(state, frameCount);
    }

    @Override
    public boolean isRemovable() {
        return isDeathAnimationFinished(DEATH_ANIMATION_NANOS, true);
    }

    @Override
    public int getAnimFrameDurationMs(String state) {
        return switch (state) {
            case "idle" -> 180;
            case "walk", "hurt" -> 100;
            case "attack" -> 90;
            case "death" -> DEATH_FRAME_DURATION_MS;
            default -> 100;
        };
    }
}
