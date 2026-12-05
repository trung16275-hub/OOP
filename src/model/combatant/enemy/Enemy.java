package model.combatant.enemy;

import map.Room;
import model.combatant.CombatTelegraph;
import model.combatant.Combatant;
import model.combatant.RoomEffect;
import model.pickup.Pickup;
import model.combatant.player.Player;
import java.awt.Rectangle;
import java.util.List;
import java.util.function.Consumer;

public abstract class Enemy extends Combatant {
    private static final long ALMOND_STUN_FIRST_NANOS = 1_100_000_000L;
    private static final long ALMOND_STUN_SECOND_NANOS = 500_000_000L;
    private static final long ALMOND_STUN_WINDOW_NANOS = 10_000_000_000L;
    private static final long ALMOND_STUN_IMMUNITY_NANOS = 6_000_000_000L;

    private boolean deathStarted;
    private long deathStartNanos;
    private long stunEndsAtNanos = System.nanoTime();
    private long stunImmuneUntilNanos;
    private long almondStunWindowEndNanos;
    private int almondStunHits;

    public void stun(long durationNanos) {
        if (durationNanos <= 0 || isDead() || isStunImmune()) {
            return;
        }
        stunEndsAtNanos = Math.max(stunEndsAtNanos, System.nanoTime() + durationNanos);
    }

    public boolean isStunImmune() {
        return !isDead() && System.nanoTime() < stunImmuneUntilNanos;
    }

    public void applyAlmondWaterStun() {
        long now = System.nanoTime();
        if (isDead() || isStunImmune()) {
            return;
        }
        if (now >= almondStunWindowEndNanos) {
            almondStunHits = 0;
        }
        almondStunHits++;
        almondStunWindowEndNanos = now + ALMOND_STUN_WINDOW_NANOS;
        if (almondStunHits == 1) {
            stun(ALMOND_STUN_FIRST_NANOS);
        } else {
            stun(ALMOND_STUN_SECOND_NANOS);
            stunImmuneUntilNanos = now + ALMOND_STUN_SECOND_NANOS + ALMOND_STUN_IMMUNITY_NANOS;
            almondStunHits = 0;
            almondStunWindowEndNanos = 0L;
        }
    }

    public boolean isStunned() {
        return !isDead() && System.nanoTime() < stunEndsAtNanos;
    }

    public boolean isTargetable() {
        return !isDead();
    }

    @Override
    protected final boolean canApplyKnockback() {
        return !isStunned();
    }

    public final String getRenderAnimState() {
        return isVisiblyStunned() ? "idle" : getAnimState();
    }

    public boolean isVisiblyStunned() {
        return isStunned();
    }

    @Override
    public void move(double dx, double dy, Room room) {
        if (!isStunned()) super.move(dx, dy, room);
    }
    private int baseDamage;
    private double detectionRange ;
    private double hitboxRadius = -1;
    private static final long CONTACT_COOLDOWN_NANOS = 10_000_000_000L; /// Thời gian 2 skill liên tiếp là 1s
    private long lastContactAttackTime;
    private boolean hasContactAttacked = false;
    private int steeringSign = 1;

    public void tryContactAttack(Player player) {
        if (player == null || player.isDead() || isDead() || isStunned()) {
            return;
        }

        if (!isWithinHitbox(player)) {
            return;
        }

        long now = System.nanoTime();
        if (!hasContactAttacked|| now - lastContactAttackTime >= CONTACT_COOLDOWN_NANOS) {
            attack(player);
            lastContactAttackTime = now;
            hasContactAttacked = true;
        }
    }


    public Enemy (String name, int maxHp, int speed, int baseDamage, double detectionRange ) {
        super(name, maxHp,speed);
        this.baseDamage = baseDamage;
        this.detectionRange = detectionRange;
    }
    public Enemy(String name, int maxHp, int speed, int baseDamage,double detectionRange, double hitboxRadius) {
        this(name, maxHp, speed, baseDamage, detectionRange);
        setHitboxRadius(hitboxRadius);
    }

    public double getHitboxRadius() {
        return hitboxRadius >= 0 ? hitboxRadius : Math.min(getWidth(), getHeight()) / 2.0;
    }

    @Override
    protected Rectangle getMovementBounds(double candidateX, double candidateY) {
        int footWidth = Math.max(1, Math.min(getWidth(), (int) Math.round(getHitboxRadius() * 0.8)));
        int footHeight = Math.max(1, getHeight() / 3);
        return new Rectangle((int) Math.round(candidateX + (getWidth() - footWidth) / 2.0),
                (int) Math.round(candidateY + getHeight() - footHeight), footWidth, footHeight);
    }

    public void setHitboxRadius(double hitboxRadius) {
        if (!Double.isFinite(hitboxRadius) || hitboxRadius < 0) {
            throw new IllegalArgumentException("Hitbox radius must be a finite, non-negative value.");
        }
        this.hitboxRadius = hitboxRadius;
    }

    /** Tests this enemy's attack circle against the player's damage-receiving area. */
    public boolean isWithinHitbox(Player player) {
        return isCircleIntersectingHurtBox(getCenterX(), getCenterY(), getHitboxRadius(), player);
    }

    protected static boolean isCircleIntersectingHurtBox(double cx, double cy, double radius, Player player) {
        if (player == null) {
            return false;
        }
        Rectangle hurtBounds = player.getHurtBounds();
        double closestX = Math.max(hurtBounds.getMinX(), Math.min(cx, hurtBounds.getMaxX()));
        double closestY = Math.max(hurtBounds.getMinY(), Math.min(cy, hurtBounds.getMaxY()));
        double dx = cx - closestX;
        double dy = cy - closestY;
        return dx * dx + dy * dy <= radius * radius;
    }

    public List<CombatTelegraph> getTelegraphs() {
        return List.of();
    }

    public int getBaseDamage() {
        return  baseDamage;
    }

    public void setBaseDamage(int baseDamage) {
        this.baseDamage = baseDamage;
    }

    @Override
    public void attack(Combatant target) {
        if (target instanceof Player player) {
            dealNormalAttackDamage(player);
        }
    }

    /** Ordinary attacks can damage the player only where the debug hitbox touches its HurtBox. */
    protected final boolean dealNormalAttackDamage(Player player) {
        if (isDead() || player == null || player.isDead() || !isWithinHitbox(player)) {
            return false;
        }
        player.takeDamage(getBaseDamage(), this);
        return true;
    }

    // Hành vi chung cho mọi Enemy.
    // Boss có thể override phương thức này và gọi super.updateBehavior(player)
    // để giữ lại hành vi đuổi theo và tấn công tiếp xúc.
    public void updateBehavior(Player player, Room room) {
        if (player == null || player.isDead() || isDead()) {
            return;
        }

        chase(player,room);
        tryContactAttack(player);
    }
    public double getDetectionRange ( )
    {
        return detectionRange ;
    }
    public boolean canDetect(Player player) {
        if (player == null || player.isDead() || this.isDead()) {
            return false;
        }
        return distanceTo(player) <= detectionRange;
    }
    public void chase(Player player, Room room) {
        if (!canDetect(player)) {
            return;
        }

        faceToward(player);

        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double distance = Math.hypot(dx, dy);

        if (distance <= 1) {
            return;
        }

        double dirX = dx / distance;
        double dirY = dy / distance;

        int enemySpeed = getSpeed();
        if (distance < enemySpeed) {
            dirX *= (distance / enemySpeed);
            dirY *= (distance / enemySpeed);
        }

        moveWithSteering(dirX, dirY, room);
    }

    /**
     * Moves along {@code (dirX, dirY)} and steers locally by ±45° / ±90° around blocking walls or props.
     */
    protected final boolean moveWithSteering(double dirX, double dirY, Room room) {
        double inputMag = Math.hypot(dirX, dirY);
        if (inputMag < 1e-6) {
            return false;
        }
        if (room == null) {
            return moveAndTrack(dirX, dirY, null);
        }

        double oldX = getX();
        double oldY = getY();
        move(dirX, dirY, room);
        double straightMoved = Math.hypot(getX() - oldX, getY() - oldY);
        double minExpected = Math.max(0.35, inputMag * Math.max(1, getSpeed()) * 0.45);
        if (straightMoved >= minExpected) {
            return true;
        }

        double bestX = getX();
        double bestY = getY();
        double bestMoved = straightMoved;

        double[] angleOffsetsDeg = {
                45.0 * steeringSign,
                -45.0 * steeringSign,
                90.0 * steeringSign,
                -90.0 * steeringSign
        };

        for (double deg : angleOffsetsDeg) {
            setX(oldX);
            setY(oldY);
            double rad = Math.toRadians(deg);
            double cos = Math.cos(rad);
            double sin = Math.sin(rad);
            double rx = dirX * cos - dirY * sin;
            double ry = dirX * sin + dirY * cos;
            move(rx, ry, room);
            double candMoved = Math.hypot(getX() - oldX, getY() - oldY);
            if (candMoved >= minExpected) {
                steeringSign = deg >= 0 ? 1 : -1;
                return true;
            }
            if (candMoved > bestMoved) {
                bestMoved = candMoved;
                bestX = getX();
                bestY = getY();
            }
        }

        setX(bestX);
        setY(bestY);
        return bestMoved > 0.05;
    }

    protected final boolean moveAndTrack(double dx, double dy, Room room) {
        double oldX = getX();
        double oldY = getY();
        move(dx, dy, room);
        return Math.hypot(getX() - oldX, getY() - oldY) > 0.05;
    }

    /**
     * Chases {@code player} inside {@code room} and returns {@code true} if the enemy actually translated.
     */
    protected final boolean chaseAndTrack(Player player, Room room) {
        double oldX = getX();
        double oldY = getY();
        chase(player, room);
        return Math.hypot(getX() - oldX, getY() - oldY) > 0.05;
    }

    /** Marks the start of the enemy's death animation if not yet started. */
    protected final void startDeathAnimation() {
        if (!deathStarted) {
            deathStarted = true;
            deathStartNanos = System.nanoTime();
        }
    }

    protected final boolean isDeathStarted() {
        return deathStarted;
    }

    protected final long getDeathStartNanos() {
        return deathStartNanos;
    }

    /** Resolves a clamped death-animation frame index from the recorded death timestamp. */
    protected final int resolveDeathFrameIndex(int frameCount, int frameDurationMs) {
        if (frameCount <= 1) {
            return 0;
        }
        startDeathAnimation();
        long elapsedMs = Math.max(0L, (System.nanoTime() - deathStartNanos) / 1_000_000L);
        int frame = (int) (elapsedMs / Math.max(1, frameDurationMs));
        return Math.min(frame, frameCount - 1);
    }

    /**
     * Returns whether this dead enemy's death animation has completed. When {@code autoStartIfMissing}
     * is {@code true}, starts the timer lazily if death happened without calling {@link #startDeathAnimation()}.
     */
    protected final boolean isDeathAnimationFinished(long totalDurationNanos, boolean autoStartIfMissing) {
        if (!isDead()) {
            return false;
        }
        if (!deathStarted) {
            if (!autoStartIfMissing) {
                return true;
            }
            startDeathAnimation();
        }
        return System.nanoTime() - deathStartNanos >= totalDurationNanos;
    }

    // Trả về tên bộ sprite trong assets/config/animations.properties (mặc định null nếu chưa có ảnh)
    public String getSpriteKey() {
        return null;
    }

    // Trả về trạng thái animation hiện tại: "idle", "run", "attack", "death"...
    public String getAnimState() {
        return "idle";
    }

    // Thời lượng mỗi frame (ms) cho trạng thái animation hiện tại.
    public int getAnimFrameDurationMs(String state) {
        return 100;
    }

    // Chỉ số frame cần vẽ cho trạng thái hiện tại (mặc định lặp theo thời gian).
    public int resolveAnimFrameIndex(String state, int frameCount) {
        if (frameCount <= 1) {
            return 0;
        }
        int duration = Math.max(1, getAnimFrameDurationMs(state));
        return (int) ((System.currentTimeMillis() / duration) % frameCount);
    }

    // Trả về true khi Enemy đã chết và hoàn tất mọi hoạt ảnh chết/phân thân để có thể xóa khỏi phòng.
    public boolean isRemovable() {
        return isDead();
    }

    public boolean shouldReplace() {
        return false;
    }

    public void onRoomEntered() {
    }

    public void updateRoomEffects(Consumer<RoomEffect> spawnEffect) {
    }

    public boolean isHitFlashing() {
        return false;
    }

    public void setAmbushSuppressed(boolean suppressed) {
    }

    public List<? extends Enemy> createReplacements(Room room) {
        return List.of();
    }

    public List<Pickup> createDeathDrops(Room room) {
        return List.of();
    }
}
