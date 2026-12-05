package model;

import game.GameClock;
import map.Room;
import model.pickup.Pickup;
import model.player.Player;
import java.awt.Rectangle;
import java.util.List;
import java.util.function.Consumer;

// File: src/enemy/Enemy.java
public abstract class Enemy extends Combatant {
    private boolean stunned;
    private long stunEndsAtNanos;
    private boolean deathStarted;
    private long deathStartNanos;

    public void stun(long durationNanos) {
        if (durationNanos <= 0 || isDead()) {
            return;
        }
        long targetEnd = GameClock.nanos() + durationNanos;
        if (!stunned || targetEnd - stunEndsAtNanos > 0) {
            stunEndsAtNanos = targetEnd;
            stunned = true;
        }
    }

    public boolean isStunned() {
        if (isDead()) {
            stunned = false;
            return false;
        }
        if (stunned && GameClock.nanos() - stunEndsAtNanos >= 0) {
            stunned = false;
        }
        return stunned;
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
    private static final long CONTACT_COOLDOWN_NANOS = 1_000_000_000L; /// Thời gian 2 skill liên tiếp là 1s
    private static final long ROOM_ENTRY_GRACE_NANOS = 600_000_000L;
    private static final double[] STEER_ANGLES_RAD = {
            Math.PI / 4.0, -Math.PI / 4.0, Math.PI / 2.0, -Math.PI / 2.0
    };
    private long lastContactAttackTime;
    private boolean hasContactAttacked = false;
    private long roomEntryGraceEndNanos;

    public void tryContactAttack(Player player) {
        if (player == null || player.isDead() || isDead() || isStunned() || isInRoomEntryGrace()) {
            return;
        }

        if (!isWithinHitbox(player)) {
            return;
        }

        long now = GameClock.nanos();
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
    public Rectangle getMovementBounds(double candidateX, double candidateY) {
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
        if (player == null) {
            return false;
        }
        Rectangle hurtBounds = player.getHurtBounds();
        double closestX = Math.max(hurtBounds.getMinX(), Math.min(getCenterX(), hurtBounds.getMaxX()));
        double closestY = Math.max(hurtBounds.getMinY(), Math.min(getCenterY(), hurtBounds.getMaxY()));
        double dx = getCenterX() - closestX;
        double dy = getCenterY() - closestY;
        double radius = getHitboxRadius();
        return dx * dx + dy * dy <= radius * radius;
    }

    public int getBaseDamage() {
        return  baseDamage;
    }

    public void setBaseDamage(int baseDamage) {
        this.baseDamage = baseDamage;
    }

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
        if (player == null || player.isDead() || this.isDead() || isInRoomEntryGrace()) {
            return false;
        }
        return distanceTo(player) <= detectionRange;
    }

    protected final boolean isInRoomEntryGrace() {
        return roomEntryGraceEndNanos > 0L && GameClock.nanos() < roomEntryGraceEndNanos;
    }

    @Override
    protected void onDamaged() {
        roomEntryGraceEndNanos = 0L;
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
        double scale = distance < enemySpeed && enemySpeed > 0 ? (distance / enemySpeed) : 1.0;

        if (!moveAndTrack(dirX * scale, dirY * scale, room)) {
            steerAroundObstacle(dirX, dirY, scale, room);
        }
    }

    private void steerAroundObstacle(double dirX, double dirY, double scale, Room room) {
        for (double angle : STEER_ANGLES_RAD) {
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double candX = (dirX * cos - dirY * sin) * scale;
            double candY = (dirX * sin + dirY * cos) * scale;
            if (moveAndTrack(candX, candY, room)) {
                return;
            }
        }
    }

    /**
     * Moves by {@code (dx, dy)} inside {@code room} and returns {@code true} if position changed significantly.
     */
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

    /** Marks the start of the enemy's death animation using {@link GameClock#nanos()} if not yet started. */
    protected final void startDeathAnimation() {
        if (!deathStarted) {
            deathStarted = true;
            deathStartNanos = GameClock.nanos();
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
        long elapsedMs = Math.max(0L, (GameClock.nanos() - deathStartNanos) / 1_000_000L);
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
        return GameClock.nanos() - deathStartNanos >= totalDurationNanos;
    }

    // Trả về tên bộ sprite trong assets/animations.properties (mặc định null nếu chưa có ảnh)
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
        return (int) ((GameClock.millis() / duration) % frameCount);
    }

    // Trả về true khi Enemy đã chết và hoàn tất mọi hoạt ảnh chết/phân thân để có thể xóa khỏi phòng.
    public boolean isRemovable() {
        return isDead();
    }

    public boolean shouldReplace() {
        return false;
    }

    public void onRoomEntered() {
        this.roomEntryGraceEndNanos = GameClock.nanos() + ROOM_ENTRY_GRACE_NANOS;
    }

    public void updateRoomEffects(Consumer<RoomEffect> spawnEffect) {
    }

    public boolean isHitFlashing() {
        return false;
    }

    /** Returns {@code true} when submerged/hidden from normal sight and debug hitboxes. */
    public boolean isConcealed() {
        return false;
    }

    /** Returns active telegraph descriptors for UI overlays (empty by default). */
    public List<CombatTelegraph> getTelegraphs() {
        return List.of();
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
