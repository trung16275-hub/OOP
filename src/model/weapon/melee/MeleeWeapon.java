package model.weapon.melee;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.Enemy;
import model.Projectile;
import model.player.Player;
import model.weapon.Weapon;

import java.awt.Rectangle;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Parameterized base class for close-range melee weapons with an asymmetric
 * swing hitbox, attack cooldown, and swing/hit sound cues.
 */
public abstract class MeleeWeapon extends Weapon {
    private final int hitboxWidth;
    private final int hitboxHeight;
    private final int hitboxOverlap;
    private final long cooldownNanos;
    private final SoundId swingSound;
    private final SoundId hitSound;
    private final String playerSpriteKey;

    protected MeleeWeapon(String name, int damage, int hitboxWidth, int hitboxHeight,
                          int hitboxOverlap, long cooldownNanos,
                          SoundId swingSound, SoundId hitSound, String playerSpriteKey) {
        super(name, damage);
        if (hitboxWidth <= 0 || hitboxHeight <= 0 || cooldownNanos < 0) {
            throw new IllegalArgumentException("Melee weapon hitbox dimensions must be positive and cooldown non-negative.");
        }
        this.hitboxWidth = hitboxWidth;
        this.hitboxHeight = hitboxHeight;
        this.hitboxOverlap = hitboxOverlap;
        this.cooldownNanos = cooldownNanos;
        this.swingSound = Objects.requireNonNull(swingSound, "swingSound");
        this.hitSound = Objects.requireNonNull(hitSound, "hitSound");
        this.playerSpriteKey = Objects.requireNonNull(playerSpriteKey, "playerSpriteKey");
    }

    @Override
    public long getAttackCooldownNanos() {
        return cooldownNanos;
    }

    @Override
    public String getPlayerSpriteKey() {
        return playerSpriteKey;
    }

    @Override
    public boolean tryAttack(Player attacker, Room room, Consumer<Projectile> spawnProjectile) {
        if (attacker == null || attacker.isDead() || room == null) {
            return false;
        }
        Rectangle hitbox = getHitbox(attacker);
        SoundService.play(swingSound);
        boolean hitAny = false;
        for (Enemy enemy : room.getEnemies()) {
            if (enemy != null && !enemy.isDead() && intersectsEnemy(hitbox, enemy)) {
                enemy.takeDamage(getDamage(), attacker);
                hitAny = true;
            }
        }
        if (hitAny) {
            SoundService.play(hitSound);
        }
        return true;
    }

    /** The strike area in world coordinates, mirrored with the attack sprite. */
    public Rectangle getHitbox(Player attacker) {
        Rectangle body = attacker.getHurtBounds();
        int x = attacker.isFacingLeft()
                ? body.x - hitboxWidth + hitboxOverlap
                : body.x + body.width - hitboxOverlap;
        int y = body.y + (body.height - hitboxHeight) / 2;
        return new Rectangle(x, y, hitboxWidth, hitboxHeight);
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
