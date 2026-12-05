package model;

//Class cho cả Player và Boss/Enemy

import game.GameClock;
import map.Room;
import java.awt.Rectangle;
import java.util.function.Consumer;

public abstract class Combatant {
    private static final int KNOCKBACK_PIXELS = 10 ; 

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
    private Action pendingAction;
    private long pendingCooldownNanos;
    private long actionCooldownNanos;
    private long lastActionNanos;

    @FunctionalInterface
    public interface Action {
        boolean execute(Room room, Consumer<Projectile> spawnProjectile);
    }

    /**
     * Checks whether an actor's collision checks should skip other living combatants
     * (e.g., player dashing cleanly past enemies).
     */
    public boolean ignoresCombatantCollision() {
        return false;
    }

    /** Resets active action cooldown to {@code delayNanos} from now (used when swapping weapons). */
    protected final void resetActionCooldown(long delayNanos) {
        pendingAction = null;
        pendingCooldownNanos = 0L;
        lastActionNanos = GameClock.nanos();
        actionCooldownNanos = Math.max(0L, delayNanos);
    }

    protected final boolean requestAction(long cooldownNanos, Action action) {
        if (isDead() || pendingAction != null
                || (actionCooldownNanos > 0 && GameClock.nanos() - lastActionNanos < actionCooldownNanos)) {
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
            lastActionNanos = GameClock.nanos();
            actionCooldownNanos = cooldownNanos;
        }
    }

    public Combatant (String name, int maxHp, int speed) {
        this.name = name;
        this.maxHp = maxHp;
        this.hp = maxHp;
        this.speed = speed;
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
        if (attacker == null) {
            takeDamage(damage);
            return;
        }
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
        if (Double.isFinite(length) && length > 0.0) {
            knockbackX = directionX / length;
            knockbackY = directionY / length;
        }
    }

    public final void applyKnockback(Room room) {
        double stepX = knockbackX;
        double stepY = knockbackY;
        knockbackX = 0;
        knockbackY = 0;
        if (room == null || isDead() || !canApplyKnockback() || (stepX == 0 && stepY == 0)) {
            return;
        }

        for (int pixel = 0; pixel < KNOCKBACK_PIXELS; pixel++) {
            boolean moved = false;
            if (Math.abs(stepX) > 1e-6) {
                Rectangle boxX = getMovementBounds(x + stepX, y);
                if (!room.checkCollision(boxX)
                        && (ignoresCombatantCollision() || !room.checkCombatantCollision(this, boxX))) {
                    x += stepX;
                    moved = true;
                }
            }
            if (Math.abs(stepY) > 1e-6) {
                Rectangle boxY = getMovementBounds(x, y + stepY);
                if (!room.checkCollision(boxY)
                        && (ignoresCombatantCollision() || !room.checkCombatantCollision(this, boxY))) {
                    y += stepY;
                    moved = true;
                }
            }
            if (!moved) {
                break;
            }
        }
    }

    protected boolean canApplyKnockback() {
        return true;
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

    public Rectangle getMovementBounds() {
        return getMovementBounds(x, y);
    }

    public Rectangle getMovementBounds(double candidateX, double candidateY) {
        return new Rectangle((int) Math.round(candidateX), (int) Math.round(candidateY), width, height);
    }

    public void move(double dx, double dy, Room room) {
        if (room == null || !Double.isFinite(dx) || !Double.isFinite(dy)) {
            return;
        }
        int steps = Math.max(1, (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)) * speed));
        for (int i = 0; i < steps; i++) {
            moveStep(dx / steps, dy / steps, room);
        }
    }

    private void moveStep(double dx, double dy, Room room) {
        double stepX = dx * speed;
        Rectangle boxX = getMovementBounds(x + stepX, y);
        if (!room.checkCollision(boxX)
                && (ignoresCombatantCollision() || !room.checkCombatantCollision(this, boxX))) {
            x += stepX;
        }

        double stepY = dy * speed;
        Rectangle boxY = getMovementBounds(x, y + stepY);
        if (!room.checkCollision(boxY)
                && (ignoresCombatantCollision() || !room.checkCombatantCollision(this, boxY))) {
            y += stepY;
        }
    }

}
