package model.weapon.melee;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.combatant.enemy.Enemy;
import model.combatant.Projectile;
import model.combatant.player.Player;
import model.weapon.Weapon;

import java.awt.Rectangle;
import java.util.function.Consumer;

public abstract class MeleeWeapon extends Weapon {
    private static final int HITBOX_WIDTH = 30;
    private static final int HITBOX_HEIGHT = 44;
    private static final int HITBOX_OVERLAP = 8;

    protected MeleeWeapon(String name, int damage) {
        super(name, damage);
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
        SoundService.play(SoundId.WEAPON_BAT_SWING);
        boolean hitAny = false;
        for (Enemy enemy : room.getEnemies()) {
            if (enemy != null && enemy.isTargetable() && intersectsEnemy(hitbox, enemy)) {
                enemy.takeDamage(getDamage(), attacker);
                hitAny = true;
            }
        }
        if (hitAny) {
            SoundService.play(SoundId.WEAPON_BAT_HIT);
        }
        return true;
    }

    /** The strike area in world coordinates, oriented along the player's 8-directional aim. */
    public Rectangle getHitbox(Player attacker) {
        Rectangle body = attacker.getHurtBounds();
        double aimX = attacker.getAimX();
        double aimY = attacker.getAimY();
        double length = Math.hypot(aimX, aimY);
        if (length == 0 || !Double.isFinite(length)) {
            aimX = attacker.isFacingLeft() ? -1.0 : 1.0;
            aimY = 0.0;
        } else {
            aimX /= length;
            aimY /= length;
        }

        boolean verticalPrimary = Math.abs(aimY) > Math.abs(aimX);
        int boxW = verticalPrimary ? HITBOX_HEIGHT : HITBOX_WIDTH;
        int boxH = verticalPrimary ? HITBOX_WIDTH : HITBOX_HEIGHT;
        double offsetX = aimX * (body.width / 2.0 + boxW / 2.0 - HITBOX_OVERLAP);
        double offsetY = aimY * (body.height / 2.0 + boxH / 2.0 - HITBOX_OVERLAP);
        int x = (int) Math.round(body.getCenterX() + offsetX - boxW / 2.0);
        int y = (int) Math.round(body.getCenterY() + offsetY - boxH / 2.0);
        return new Rectangle(x, y, boxW, boxH);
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
