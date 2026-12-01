package model;

//Class cho cả Player và Boss/Enemy

import map.Room;
import java.awt.Rectangle;
import java.util.function.Consumer;

public abstract class Combatant {
    private static final int KNOCKBACK_PIXELS = 20 ;

    private String name;
    private int hp;
    private int maxHp;
    private int speed;

    // Tọa độ và kích thước trong không gian game
    protected double x;
    protected double y;
    protected int width;
    protected int height;
    private double facingX;
    private double facingY;
    private double knockbackX;
    private double knockbackY;
    private double hitboxRadius = -1;
    private Action pendingAction;
    private long pendingCooldownNanos;
    private long actionCooldownNanos;
    private long lastActionNanos;

    @FunctionalInterface
    public interface Action {
        boolean execute(Room room, Consumer<Projectile> spawnProjectile);
    }

    protected final boolean requestAction(long cooldownNanos, Action action) {
        if (isDead() || pendingAction != null
                || (actionCooldownNanos > 0 && System.nanoTime() - lastActionNanos < actionCooldownNanos)) {
            return false;
        }
        pendingAction = action;
        pendingCooldownNanos = cooldownNanos;
        return true;
    }

    public final void updateAction(Room room, Consumer<Projectile> spawnProjectile) {
        Action action = pendingAction;
        long cooldownNanos = pendingCooldownNanos;
        pendingAction = null;
        if (action != null && !isDead() && action.execute(room, spawnProjectile)) {
            lastActionNanos = System.nanoTime();
            actionCooldownNanos = cooldownNanos;
        }
    }

    public Combatant (String name, int maxHp, int speed) {
        this.name = name;
        this.maxHp = maxHp;
        this.hp = maxHp;
        this.speed = speed;
    }
    public Combatant(String name, int maxHp, int speed, double hitboxRadius) {
        this(name, maxHp, speed);
        setHitboxRadius(hitboxRadius);
    }

    public String getName() {
        return name;
    }

    public int getSpeed() {
        return speed;
    }

    public int getHp() {
        return hp;
    }

    public int getMaxHp() {
        return maxHp;
    }

    public double getX() {
        return x;
    }

    public void setX(double x) {
        this.x = x;
    }

    public double getY() {
        return y;
    }

    public void setY(double y) {
        this.y = y;
    }

    public int getWidth() {
        return width;
    }

    public void setWidth(int width) {
        this.width = width;
    }

    public int getHeight() {
        return height;
    }

    public void setHeight(int height) {
        this.height = height;
    }

    public double getFacingX() {
        return facingX;
    }

    public double getFacingY() {
        return facingY;
    }

    public void setFacingX(double facingX) {
        this.facingX = facingX > 0 ? 1 : (facingX < 0 ? -1 : 0);
    }

    public double getCenterX() {
        return x + width / 2.0;
    }

    public double getCenterY() {
        return y + height / 2.0;
    }

    public double distanceTo(Combatant other) {
        if (other == null) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.hypot(other.getCenterX() - getCenterX(), other.getCenterY() - getCenterY());
    }

    public double getHitboxRadius() {
        return hitboxRadius >= 0 ? hitboxRadius : Math.min(width, height) / 2.0;
    }

    public void setHitboxRadius(double hitboxRadius) {
        if (!Double.isFinite(hitboxRadius) || hitboxRadius < 0) {
            throw new IllegalArgumentException("Hitbox radius must be a finite, non-negative value.");
        }
        this.hitboxRadius = hitboxRadius;
    }

    public boolean isWithinHitbox(Combatant other) {
        if (other == null || other == this) {
            return false;
        }

        double dx = (other.getX() + other.getWidth() / 2.0)- (getX() + getWidth() / 2.0);
        double dy = (other.getY() + other.getHeight() / 2.0)- (getY() + getHeight() / 2.0);
        double radius = getHitboxRadius() + other.getHitboxRadius();

        return dx * dx + dy * dy <= radius * radius;
    }

    public void faceToward(Combatant other) {
        if (other == null || other == this) {
            return;
        }

        double dx = (other.getX() + other.getWidth() / 2.0)- (getX() + getWidth() / 2.0);
        double dy = (other.getY() + other.getHeight() / 2.0)- (getY() + getHeight() / 2.0);
        double distance = Math.sqrt(dx * dx + dy * dy);

        if (distance > 0) {
            facingX = dx / distance;
            facingY = dy / distance;
        }
    }

    public void resetFacing() {
        facingX = 0;
        facingY = 0;
    }

    public void takeDamage(int dmg) {
    if (dmg <= 0 || isDead()) {
        return;
    }

    int oldHp = this.hp;
    this.hp = Math.max(0, this.hp - dmg);

    if (this.hp < oldHp) {
        onDamaged();
    }
}

protected void onDamaged() {
    // Mặc định không làm gì.
    // Boss có thể override để xử lý animation Hurt/Death.
}

    public final void takeDamage(int damage, Combatant attacker) {
        takeDamage(damage, getCenterX() - attacker.getCenterX(), getCenterY() - attacker.getCenterY());
    }

    public final void takeDamage(int damage, double directionX, double directionY) {
        int previousHp = getHp();
        takeDamage(damage);
        if (getHp() >= previousHp || isDead()) {
            return;
        }

        if (directionX == 0 && directionY == 0) {
            directionX = -getFacingX();
            directionY = -getFacingY();
            if (directionX == 0 && directionY == 0) {
                directionX = -1;
            }
        }
        double length = Math.hypot(directionX, directionY);
        if (Double.isFinite(length)) {
            knockbackX = directionX / length;
            knockbackY = directionY / length;
        }
    }

    public final void applyKnockback(Room room) {
        double stepX = knockbackX;
        double stepY = knockbackY;
        knockbackX = 0;
        knockbackY = 0;
        if (room == null || isDead() || (stepX == 0 && stepY == 0)) {
            return;
        }

        for (int pixel = 0; pixel < KNOCKBACK_PIXELS; pixel++) {
            Rectangle bounds = getMovementBounds(x + stepX, y + stepY);
            if (bounds.x < 0 || bounds.y < 0
                    || bounds.x + bounds.width > room.getWidth() * Room.TILE_SIZE
                    || bounds.y + bounds.height > room.getHeight() * Room.TILE_SIZE
                    || room.checkCollision(bounds)) {
                break;
            }
            x += stepX;
            y += stepY;
        }
    }

    public boolean isDead() {
        return hp<=0;
    }
    public void heal(int amount) {
    if (isDead() || amount <= 0) {
        return;
    }
    this.hp = Math.min(this.maxHp, this.hp + amount);
    }

    public abstract void attack(Combatant target) ;

    protected Rectangle getMovementBounds(double candidateX, double candidateY) {
        return new Rectangle((int) Math.round(candidateX), (int) Math.round(candidateY), width, height);
    }

    public void move(double dx, double dy, Room room) {

        double stepX = dx * speed;
        double stepY = dy * speed;

        Rectangle boxX = getMovementBounds(x + stepX, y);
        if (!room.checkCollision(boxX)) {
            x += stepX;
        } else {
            double signX = Math.signum(stepX);
            while (Math.abs(stepX) >= 1.0) {
                Rectangle microX = getMovementBounds(x + signX, y);
                if (room.checkCollision(microX)) break;
                x += signX;
                stepX -= signX;
            }
        }

        Rectangle boxY = getMovementBounds(x, y + stepY);
        if (!room.checkCollision(boxY)) {
            y += stepY;
        } else {
            double signY = Math.signum(stepY);
            while (Math.abs(stepY) >= 1.0) {
                Rectangle microY = getMovementBounds(x, y + signY);
                if (room.checkCollision(microY)) break;
                y += signY;
                stepY -= signY;
            }
        }

    }

}
