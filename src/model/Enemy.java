package model;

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

    public void stun(long durationNanos) {
        if (durationNanos <= 0 || isDead()) {
            return;
        }
        long targetEnd = System.nanoTime() + durationNanos;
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
        if (stunned && System.nanoTime() - stunEndsAtNanos >= 0) {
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
    private long lastContactAttackTime;
    private boolean hasContactAttacked = false;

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

    // Khoảng cách giữa hai tâm nhân vật
    double dx = player.getCenterX() - getCenterX();
    double dy = player.getCenterY() - getCenterY();
    double distance = Math.hypot(dx, dy);

    // Tránh chia cho 0 và dừng khi đến gần Player
    if (distance <= 1) {
        return;
    }

    // Chuẩn hóa vector hướng và di chuyển

    double dirX = dx / distance;
    double dirY = dy / distance;

    int enemySpeed = getSpeed();
    if (distance < enemySpeed) {
        dirX *= (distance / enemySpeed);
        dirY *= (distance / enemySpeed);
    }

    move(dirX, dirY, room);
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
