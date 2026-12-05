package model.weapon.melee;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import map.RoomPhysics;
import model.Enemy;
import model.Projectile;
import model.player.Player;
import model.weapon.Weapon;

import java.awt.Rectangle;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Parameterized base class for close-range melee weapons with 8-direction
 * reach hitboxes, wall line-of-sight gating, attack cooldowns, and audio cues.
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
            if (enemy != null && !enemy.isDead() && !enemy.isConcealed()
                    && intersectsEnemy(hitbox, enemy)
                    && RoomPhysics.hasLineOfSight(room,
                    attacker.getCenterX(), attacker.getCenterY(),
                    enemy.getCenterX(), enemy.getCenterY())) {
                enemy.takeDamage(getDamage(), attacker);
                hitAny = true;
            }
        }
        if (hitAny) {
            SoundService.play(hitSound);
        }
        return true;
    }

    /** The strike area in world coordinates, oriented toward the player's 8-direction aim. */
    public Rectangle getHitbox(Player attacker) {
        Rectangle body = attacker.getHurtBounds();
        double ax = attacker.getAimX();
        double ay = attacker.getAimY();
        if (ax == 0.0 && ay == 0.0) {
            ax = attacker.isFacingLeft() ? -1.0 : 1.0;
        }
        double len = Math.hypot(ax, ay);
        double dirX = ax / len;
        double dirY = ay / len;

        boolean verticalDominant = Math.abs(dirY) > Math.abs(dirX) + 0.25;
        boolean diagonal = Math.abs(dirX) > 0.25 && Math.abs(dirY) > 0.25;
        int w = diagonal ? Math.max(hitboxWidth, hitboxHeight)
                : (verticalDominant ? hitboxHeight : hitboxWidth);
        int h = diagonal ? Math.max(hitboxWidth, hitboxHeight)
                : (verticalDominant ? hitboxWidth : hitboxHeight);

        double horizontalReach = (body.width + w) / 2.0 - hitboxOverlap;
        double verticalReach = (body.height + h) / 2.0 - hitboxOverlap;
        double centerX = body.getCenterX() + dirX * horizontalReach;
        double centerY = body.getCenterY() + dirY * verticalReach;
        return new Rectangle(
                (int) Math.round(centerX - w / 2.0),
                (int) Math.round(centerY - h / 2.0),
                w,
                h
        );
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
