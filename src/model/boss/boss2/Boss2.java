
package model.boss.boss2;

import audio.SoundId;
import audio.SoundService;
import model.Enemy;
import model.boss.Boss;
import model.Projectile;
import model.pickup.FirearmPickup;
import model.pickup.Pickup;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.firearm.Ak47;
import map.Room;
import java.awt.Point;
import java.util.List;

public class Boss2 extends Boss {

    // =========================
    // CHỈ SỐ CƠ BẢN
    // =========================

    private static final String DEFAULT_NAME = "The Boiler Cathedral";
    private static final int DEFAULT_MAX_HP = 240;
    private static final int DEFAULT_SPEED = 2;
    private static final int DEFAULT_BASE_DAMAGE = 10;
    private static final double DEFAULT_DETECTION_RANGE = 900;
    private static final double DEFAULT_HITBOX_RADIUS = 50;
    private static final int DEFAULT_WIDTH = 160;
    private static final int DEFAULT_HEIGHT = 160;

    // =========================
    // KỸ NĂNG PHUN AXIT
    // =========================

    private static final int ACID_DAMAGE = 12;
    private static final long ACID_COOLDOWN = 2_800_000_000L;
    private static final double PHASE2_HP_THRESHOLD = 0.60;
    private static final double ACID_FAN_ANGLE_RAD = Math.toRadians(18.0);

    private static final long ATTACK_ANIMATION_DURATION = 450_000_000L;
    private boolean attackAnimActive;
    private long attackAnimationStart;
    private long attackAnimationEnd;
    private int acidShotCount;

    // =========================
    // KỸ NĂNG NỔ AXIT
    // =========================

    private static final int EXPLOSION_DAMAGE = 20;
    private static final double EXPLOSION_TRIGGER_RANGE = 90;
    private static final double EXPLOSION_RADIUS = 110;

    private static final long EXPLOSION_COOLDOWN = 5_000_000_000L;
    private static final long EXPLOSION_CHARGE_DURATION = 550_000_000L;
    private static final long EXPLOSION_DURATION = 500_000_000L;

    private boolean hasExploded;
    private long lastExplosion;
    private long explosionChargeStart;
    private long explosionStart;
    private boolean explosionCharging;
    private boolean exploding;

    // =========================
    // KỸ NĂNG TÁCH ĐÔI
    // =========================

    private static final double SPLIT_HP_THRESHOLD = 0.30;
    private static final long SPLIT_ANIMATION_DURATION = 700_000_000L;
    private static final long STRAFE_FLIP_INTERVAL_NANOS = 2_200_000_000L;
    private static final int DEATH_FRAME_COUNT = 8;
    private static final int DEATH_FRAME_DURATION_MS = 110;
    private static final long DEATH_ANIMATION_DURATION = (long) DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_MS * 1_000_000L;

    private boolean splitTriggered;
    private boolean splitRequested;
    private long splitAnimationStart;
    private long splitAnimationEnd;
    private int strafeSign = 1;
    private boolean hasStrafeFlipped;
    private long nextStrafeFlipTime;
    private boolean deathStarted;
    private long deathStartTime;

    // =========================
    // TRẠNG THÁI ANIMATION
    // =========================

    private boolean moving;


    // =========================
    // CONSTRUCTOR
    // =========================

    public Boss2() {
        this(DEFAULT_HITBOX_RADIUS);
    }

    public Boss2(double hitboxRadius) {
        super(
                DEFAULT_NAME,
                DEFAULT_MAX_HP,
                DEFAULT_SPEED,
                DEFAULT_BASE_DAMAGE,
                DEFAULT_DETECTION_RANGE,
                hitboxRadius
        );

        setWidth(DEFAULT_WIDTH);
        setHeight(DEFAULT_HEIGHT);
    }

    // =========================
    // CẬP NHẬT HÀNH VI
    // =========================

    @Override
    public void updateBehavior(Player player, Room room) {

        long now = System.nanoTime();

        if (exploding && now - explosionStart >= EXPLOSION_DURATION) {
            exploding = false;
        }

        if (isDead()) {
            explosionCharging = false;
            exploding = false;
            moving = false;
            return;
        }

        if (player == null) {
            explosionCharging = false;
            moving = false;
            return;
        }

        // Đang thực hiện tách đôi
        if (splitTriggered) {
            explosionCharging = false;
            moving = false;
            return;
        }

        if (!canDetect(player)) {
            explosionCharging = false;
            moving = false;
            return;
        }

        faceToward(player);

        double distance = distanceTo(player);

        // =========================
        // KỸ NĂNG NỔ AXIT (CÓ TELEGRAPH)
        // =========================

        if (explosionCharging) {
            moving = false;
            if (now - explosionChargeStart >= EXPLOSION_CHARGE_DURATION) {
                explosionCharging = false;
                exploding = true;
                explosionStart = now;
                lastExplosion = now;
                hasExploded = true;
                SoundService.play(SoundId.BOSS2_ACID_EXPLOSION);

                if (distance <= EXPLOSION_RADIUS) {
                    player.takeDamage(EXPLOSION_DAMAGE, this);
                }
            }
            return;
        }

        boolean explosionReady = !hasExploded || now - lastExplosion >= EXPLOSION_COOLDOWN;
        if (distance <= EXPLOSION_TRIGGER_RANGE && !exploding && explosionReady) {

            explosionCharging = true;
            explosionChargeStart = now;
            moving = false;
            return;
        }

        // =========================
        // DI CHUYỂN VÀ PHUN AXIT
        // =========================

        if (distance > 190) {
            double oldX = getX();
            double oldY = getY();
            chase(player, room);
            moving = getX() != oldX || getY() != oldY;
        } else if (distance >= 95) {
            if (!hasStrafeFlipped || now - nextStrafeFlipTime >= 0L) {
                strafeSign = -strafeSign;
                nextStrafeFlipTime = now + STRAFE_FLIP_INTERVAL_NANOS;
                hasStrafeFlipped = true;
            }
            double dx = player.getCenterX() - getCenterX();
            double dy = player.getCenterY() - getCenterY();
            double len = Math.hypot(dx, dy);
            if (len > 0.001) {
                double sx = (-dy / len) * strafeSign * 0.85;
                double sy = (dx / len) * strafeSign * 0.85;
                double oldX = getX();
                double oldY = getY();
                move(sx, sy, room);
                if (Math.hypot(getX() - oldX, getY() - oldY) < 0.2) {
                    strafeSign = -strafeSign;
                }
                moving = Math.hypot(getX() - oldX, getY() - oldY) > 0.05;
            } else {
                moving = false;
            }
        } else if (!explosionReady) {
            double dx = getCenterX() - player.getCenterX();
            double dy = getCenterY() - player.getCenterY();
            double len = Math.hypot(dx, dy);
            if (len > 0.001) {
                double oldX = getX();
                double oldY = getY();
                move((dx / len) * 0.75, (dy / len) * 0.75, room);
                moving = Math.hypot(getX() - oldX, getY() - oldY) > 0.05;
            } else {
                moving = false;
            }
        } else {
            moving = false;
        }

        if (distance > EXPLOSION_TRIGGER_RANGE || !explosionReady) {
            if (requestAction(ACID_COOLDOWN, (currentRoom, spawnProjectile) -> {
                if (spawnProjectile == null) {
                    return false;
                }
                double dx = player.getCenterX() - getCenterX();
                double dy = player.getCenterY() - getCenterY();
                if (dx != 0 || dy != 0) {
                    SoundService.play(SoundId.ENEMY_ACID_SPIT);
                    acidShotCount++;
                    boolean fanShot = getHp() <= DEFAULT_MAX_HP * PHASE2_HP_THRESHOLD && (acidShotCount % 2 == 0);
                    if (fanShot) {
                        double baseAngle = Math.atan2(dy, dx);
                        for (int offset = -1; offset <= 1; offset++) {
                            double angle = baseAngle + offset * ACID_FAN_ANGLE_RAD;
                            spawnProjectile.accept(new Projectile(
                                    getCenterX(), getCenterY(),
                                    Math.cos(angle), Math.sin(angle),
                                    ACID_PROJECTILE_SPEED, getAcidDamage(), ACID_PROJECTILE_SIZE, Projectile.Kind.ACID));
                        }
                    } else {
                        spawnProjectile.accept(new Projectile(getCenterX(), getCenterY(), dx, dy,
                                ACID_PROJECTILE_SPEED, getAcidDamage(), ACID_PROJECTILE_SIZE, Projectile.Kind.ACID));
                    }
                }
                return true;
            })) {
                attackAnimActive = true;
                attackAnimationStart = now;
                attackAnimationEnd = now + ATTACK_ANIMATION_DURATION;
            }
        }
    }

    // =========================
    // NHẬN SÁT THƯƠNG
    // =========================

    @Override
    public void takeDamage(int damage) {

        if (damage <= 0 || isDead() || splitTriggered) {
            return;
        }

        super.takeDamage(damage);

        if (isDead()) {
            moving = false;
            explosionCharging = false;
            exploding = false;
            deathStarted = true;
            deathStartTime = System.nanoTime();
            SoundService.play(SoundId.BOSS_DEATH_ROAR);
            return;
        }

        // Kích hoạt tách đôi khi HP còn 30%
        if (getHp() <= DEFAULT_MAX_HP * SPLIT_HP_THRESHOLD) {

            splitTriggered = true;
            splitRequested = true;

            moving = false;
            SoundService.play(SoundId.ENEMY_SPLIT);
            SoundService.play(SoundId.BOSS2_ROAR);

            splitAnimationStart = System.nanoTime();
            splitAnimationEnd =
                    splitAnimationStart + SPLIT_ANIMATION_DURATION;
        }
    }

    // =========================
    // HỖ TRỢ GAMEPANEL
    // =========================

    public int getAcidDamage() {
        return ACID_DAMAGE;
    }

    public double getExplosionRadius() {
        return EXPLOSION_RADIUS;
    }

    public boolean isExploding() {
        return exploding;
    }

    public boolean isExplosionCharging() {
        return !isDead() && !splitTriggered && explosionCharging;
    }

    public double getExplosionChargeProgress() {
        if (!explosionCharging) {
            return 0.0;
        }
        return Math.min(1.0, Math.max(0.0,
                (System.nanoTime() - explosionChargeStart) / (double) EXPLOSION_CHARGE_DURATION));
    }

    public double getSplitHpThreshold() {
        return SPLIT_HP_THRESHOLD;
    }

    @Override
    public boolean isHealthBarEnraged() {
        return !isDead() && getHp() <= getMaxHp() * PHASE2_HP_THRESHOLD;
    }

    @Override
    public double getHealthBarMarkerRatio() {
        return SPLIT_HP_THRESHOLD;
    }

    public boolean consumeSplitRequest() {

        if (!splitRequested) {
            return false;
        }

        splitRequested = false;
        return true;
    }

    public boolean isSplitTriggered() {
        return splitTriggered;
    }

    // Kiểm tra hoạt ảnh phân thân đã kết thúc
    public boolean isSplitAnimationFinished() {
        return splitTriggered
                && System.nanoTime() >= splitAnimationEnd;
    }

    @Override
    public boolean shouldReplace() {
        return isSplitAnimationFinished();
    }

    @Override
    public List<Boss2Minion> createReplacements(Room room) {
        return List.of(
                createMinionAt(room, getX() - 10, getY() + 28),
                createMinionAt(room, getX() + 65, getY() + 28)
        );
    }

    @Override
    public List<Pickup> createDeathDrops(Room room) {
        return createFinalAk47Drop(this, room);
    }

    static List<Pickup> createFinalAk47Drop(Enemy source, Room room) {
        if (room == null) {
            return List.of();
        }
        boolean lastBoss2Entity = room.getEnemies().stream()
                .noneMatch(e -> e != source && (e instanceof Boss2 || e instanceof Boss2Minion));
        if (!lastBoss2Entity) {
            return List.of();
        }
        int propW = 48;
        int propH = 18;
        Point spot = room.findDropPosition(source.getCenterX(), source.getCenterY(), propW, propH, true);
        return List.of(new FirearmPickup(
                new RoomProp("/pickups/weapon/item_ak47.png", spot.x, spot.y, propW, propH, false),
                new Ak47(true)
        ));
    }

    private Boss2Minion createMinionAt(Room room, double spawnX, double spawnY) {
        Boss2Minion minion = new Boss2Minion(spawnX, spawnY);
        if (room != null && room.checkCollision(new java.awt.Rectangle(
                (int) Math.round(spawnX), (int) Math.round(spawnY),
                minion.getWidth(), minion.getHeight()))) {
            double fallbackX = getCenterX() - minion.getWidth() / 2.0;
            double fallbackY = getCenterY() - minion.getHeight() / 2.0;
            return new Boss2Minion(fallbackX, fallbackY);
        }
        return minion;
    }

    // =========================
    // HỖ TRỢ ANIMATION
    // =========================

    public static final double ACID_PROJECTILE_SPEED = 5.5;
    public static final int ACID_PROJECTILE_SIZE = 12;

    @Override
    public void onRoomEntered() {
        if (!isDead()) {
            SoundService.play(SoundId.BOSS2_ROAR);
        }
    }

    @Override
    public String getSpriteKey() {
        return "boss2";
    }

    @Override
    public int getAnimFrameDurationMs(String state) {
        return switch (state) {
            case "run" -> 110;
            case "attack" -> 75;
            case "back_burst" -> 62;
            case "split" -> 100;
            case "hurt" -> 100;
            case "death" -> DEATH_FRAME_DURATION_MS;
            default -> 160;
        };
    }

    @Override
    public int resolveAnimFrameIndex(String state, int frameCount) {
        if (frameCount <= 1) {
            return 0;
        }
        long startNanos;
        boolean hasStart;
        switch (state) {
            case "attack" -> {
                hasStart = attackAnimActive;
                startNanos = attackAnimationStart;
            }
            case "back_burst" -> {
                hasStart = exploding || explosionCharging;
                startNanos = exploding ? explosionStart : explosionChargeStart;
            }
            case "split" -> {
                hasStart = splitTriggered;
                startNanos = splitAnimationStart;
            }
            case "death" -> {
                hasStart = deathStarted;
                startNanos = deathStartTime;
            }
            default -> {
                hasStart = false;
                startNanos = 0L;
            }
        }
        if (hasStart) {
            long elapsedMs = Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
            int frame = (int) (elapsedMs / Math.max(1, getAnimFrameDurationMs(state)));
            return Math.min(frame, frameCount - 1);
        }
        return super.resolveAnimFrameIndex(state, frameCount);
    }

    @Override
    public boolean isRemovable() {
        return isDead() && (!deathStarted || System.nanoTime() - deathStartTime >= DEATH_ANIMATION_DURATION);
    }

    @Override
    public String getAnimState() {

        long now = System.nanoTime();

        if (isDead()) {
            return "death";
        }

        if (splitTriggered && now - splitAnimationEnd < 0L) {
            return "split";
        }

        if (exploding || explosionCharging) {
            return "back_burst";
        }

        if (attackAnimActive && now - attackAnimationEnd < 0L) {
            return "attack";
        }
        attackAnimActive = false;

        if (moving) {
            return "run";
        }

        return "idle";
    }
}
