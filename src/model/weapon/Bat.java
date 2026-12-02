package model.weapon;

import map.Room;
import model.Enemy;
import model.Projectile;
import model.player.Player;
import java.awt.Rectangle;
import java.util.function.Consumer;

public class Bat extends Weapon {
    private static final String DEFAULT_NAME = "Bat";
    private static final int DEFAULT_DAMAGE = 15;
    private static final int HITBOX_WIDTH = 30 ;
    private static final int HITBOX_HEIGHT = 44;
    private static final int HITBOX_OVERLAP = 8;

    public Bat() {
        super(DEFAULT_NAME, DEFAULT_DAMAGE);
    }

    @Override
    public long getAttackCooldownNanos() {
        return 450_000_000L;
    }

    @Override
    public boolean tryAttack(Player attacker, Room room, Consumer<Projectile> spawnProjectile) {
        if (attacker == null || attacker.isDead() || room == null) {
            return false;
        }
        Rectangle hitbox = getHitbox(attacker);
        for (Enemy enemy : room.getEnemies()) {
            if (enemy != null && !enemy.isDead() && intersectsEnemy(hitbox, enemy)) {
                enemy.takeDamage(getDamage(), attacker);
            }
        }
        return true;
    }

    /** The bat's strike area in world coordinates, mirrored with the attack sprite. */
    public Rectangle getHitbox(Player attacker) {
        Rectangle body = attacker.getHurtBounds();
        int x = attacker.isFacingLeft()
                ? body.x - HITBOX_WIDTH + HITBOX_OVERLAP
                : body.x + body.width - HITBOX_OVERLAP;
        int y = body.y + (body.height - HITBOX_HEIGHT) / 2;
        return new Rectangle(x, y, HITBOX_WIDTH, HITBOX_HEIGHT);
    }

    private boolean intersectsEnemy(Rectangle hitbox, Enemy enemy) {
        double closestX = Math.max(hitbox.getMinX(), Math.min(enemy.getCenterX(), hitbox.getMaxX()));
        double closestY = Math.max(hitbox.getMinY(), Math.min(enemy.getCenterY(), hitbox.getMaxY()));
        double dx = enemy.getCenterX() - closestX;
        double dy = enemy.getCenterY() - closestY;
        double radius = enemy.getHitboxRadius();
        return dx * dx + dy * dy <= radius * radius;
    }
}
