package model;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.player.Player;

import java.awt.Rectangle;

/** A straight-moving projectile that sweeps for targets and stops on wall contact. */
public class Projectile {
    public enum Kind {
        BULLET(1.0, 0),
        ACID(0.5, 2_000_000_000L),
        POISON(0.85, 4_000_000_000L),
        ALMOND_WATER(1.0, 0);

        private final double slowMultiplier;
        private final long slowDurationNanos;

        Kind(double slowMultiplier, long slowDurationNanos) {
            this.slowMultiplier = slowMultiplier;
            this.slowDurationNanos = slowDurationNanos;
        }

        private void applyHitEffect(Player target) {
            if (slowDurationNanos > 0) {
                target.getMovementEffects().applySlow(this, slowMultiplier, slowDurationNanos);
            }
        }
    }

    private static final int DEFAULT_SIZE = 8;
    private static final double MAX_COLLISION_STEP = 2.0;
    private static final long ALMOND_WATER_STUN_NANOS = 3_000_000_000L;

    private double x;
    private double y;
    private double sweepStartX;
    private double sweepStartY;
    private final double directionX;
    private final double directionY;
    private final double speed;
    private final int damage;
    private final int size;
    private final Kind kind;
    private final double maxDistance;
    private double traveledDistance;
    private boolean active = true;

    public Projectile(double x, double y, double directionX, double directionY, double speed, int damage) {
        this(x, y, directionX, directionY, speed, damage, DEFAULT_SIZE);
    }

    public Projectile(double x, double y, double directionX, double directionY, double speed, int damage, int size) {
        this(x, y, directionX, directionY, speed, damage, size, Kind.BULLET);
    }

    public Projectile(double x, double y, double directionX, double directionY, double speed,
                      int damage, int size, Kind kind) {
        this(x, y, directionX, directionY, speed, damage, size, kind, Double.POSITIVE_INFINITY);
    }

    public Projectile(double x, double y, double directionX, double directionY, double speed,
                      int damage, int size, Kind kind, double maxDistance) {
        double length = Math.hypot(directionX, directionY);
        if (!Double.isFinite(length) || length == 0) {
            throw new IllegalArgumentException("Projectile direction must be finite and non-zero.");
        }
        if (!Double.isFinite(speed) || speed <= 0 || damage < 0 || size <= 0
                || Double.isNaN(maxDistance) || maxDistance <= 0 || kind == null) {
            throw new IllegalArgumentException("Projectile parameters must be valid and non-null.");
        }

        this.x = x;
        this.y = y;
        this.sweepStartX = x;
        this.sweepStartY = y;
        this.directionX = directionX / length;
        this.directionY = directionY / length;
        this.speed = speed;
        this.damage = damage;
        this.size = size;
        this.kind = kind;
        this.maxDistance = maxDistance;
    }

    /** Advances along a straight line and deactivates on wall contact, recording the swept segment. */
    public void update(Room room) {
        if (!active) {
            return;
        }
        if (room == null) {
            active = false;
            return;
        }

        sweepStartX = x;
        sweepStartY = y;
        double distanceX = directionX * speed;
        double distanceY = directionY * speed;
        int steps = Math.max(1, (int) Math.ceil(Math.max(Math.abs(distanceX), Math.abs(distanceY)) / MAX_COLLISION_STEP));
        double stepX = distanceX / steps;
        double stepY = distanceY / steps;

        double stepDist = Math.hypot(stepX, stepY);
        for (int i = 0; i < steps; i++) {
            x += stepX;
            y += stepY;
            traveledDistance += stepDist;
            if (x < 0 || y < 0 || x >= room.getWidth() * Room.TILE_SIZE
                    || y >= room.getHeight() * Room.TILE_SIZE
                    || room.checkCollision(getBounds())) {
                if (kind == Kind.BULLET) {
                    SoundService.play(SoundId.COMBAT_BULLET_WALL);
                }
                active = false;
                return;
            }
            if (traveledDistance >= maxDistance) {
                active = false;
                return;
            }
        }
    }

    /**
     * Checks whether the projectile's latest swept path intersects {@code target},
     * using {@link Player#getHurtBounds()} for players and {@link Enemy#getHitboxRadius()} for enemies.
     * Note: still tests along the non-walled swept segment if the projectile terminated cleanly,
     * though callers only check active projectiles or prior to removal.
     */
    public boolean hits(Combatant target) {
        if (!active || target == null || target.isDead()) {
            return false;
        }
        double distMoved = Math.hypot(x - sweepStartX, y - sweepStartY);
        int samples = Math.max(1, (int) Math.ceil(distMoved / MAX_COLLISION_STEP));
        double halfSize = size / 2.0;

        if (target instanceof Player player) {
            if (player.isInvulnerable()) {
                return false;
            }
            Rectangle hurt = player.getHurtBounds();
            for (int i = 0; i <= samples; i++) {
                double t = i / (double) samples;
                double sx = sweepStartX + (x - sweepStartX) * t;
                double sy = sweepStartY + (y - sweepStartY) * t;
                Rectangle box = getBoundsAt(sx, sy);
                if (box.intersects(hurt)) {
                    return true;
                }
            }
            return false;
        }

        if (target instanceof Enemy enemy) {
            if (enemy.isConcealed()) {
                return false;
            }
            double reach = enemy.getHitboxRadius() + halfSize;
            double reachSq = reach * reach;
            double ex = enemy.getCenterX();
            double ey = enemy.getCenterY();
            for (int i = 0; i <= samples; i++) {
                double t = i / (double) samples;
                double sx = sweepStartX + (x - sweepStartX) * t;
                double sy = sweepStartY + (y - sweepStartY) * t;
                double dx = ex - sx;
                double dy = ey - sy;
                if (dx * dx + dy * dy <= reachSq) {
                    return true;
                }
            }
            return false;
        }

        Rectangle fallback = new Rectangle((int) Math.floor(target.getX()), (int) Math.floor(target.getY()),
                target.getWidth(), target.getHeight());
        return getBounds().intersects(fallback);
    }

    public void hitPlayer(Player target) {
        if (!active || target == null || target.isDead()) {
            return;
        }
        hitCombatant(target);
        kind.applyHitEffect(target);
    }

    public void hitCombatant(Combatant target) {
        if (!active || target == null || target.isDead()) {
            return;
        }
        if (target instanceof Enemy) {
            SoundService.play(SoundId.COMBAT_FLESH_HIT);
        }
        target.takeDamage(damage, directionX, directionY);
        if (kind == Kind.ALMOND_WATER && target instanceof Enemy enemy && !enemy.isDead() && !enemy.isConcealed()) {
            enemy.stun(ALMOND_WATER_STUN_NANOS);
        }
        deactivate();
    }

    public Rectangle getBounds() {
        return getBoundsAt(x, y);
    }

    private Rectangle getBoundsAt(double centerX, double centerY) {
        return new Rectangle(
                (int) Math.round(centerX - size / 2.0),
                (int) Math.round(centerY - size / 2.0),
                size,
                size
        );
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public int getDamage() {
        return damage;
    }

    public Kind getKind() {
        return kind;
    }

    public boolean isActive() {
        return active;
    }

    public void deactivate() {
        active = false;
    }
}
