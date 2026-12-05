package model.weapon.firearm;

import java.util.function.Consumer;
import model.combatant.Projectile;
import model.pickup.AmmoPickup;
import model.combatant.player.Player;

/** Close-to-mid-range pump shotgun firing a multi-pellet spread per shell. */
public class Shotgun extends Firearm {
    private static final int PELLET_DAMAGE = 8;
    private static final int PELLET_COUNT = 5;
    private static final double SPREAD_ANGLE_RAD = Math.toRadians(24.0);
    private static final int MAGAZINE_SIZE = 8;
    private static final long SHOT_INTERVAL_MS = 650;
    private static final long RELOAD_DURATION_MS = 1100;
    private static final double PELLET_SPEED_PIXELS_PER_TICK = 13.0;
    private static final int PELLET_SIZE = 6;
    private static final double PELLET_MAX_DISTANCE = 340.0;

    public Shotgun() {
        this(true);
    }

    public Shotgun(boolean loaded) {
        super("Shotgun", PELLET_DAMAGE, AmmoPickup.Kind.SHOTGUN, SHOT_INTERVAL_MS,
                PELLET_SPEED_PIXELS_PER_TICK, MAGAZINE_SIZE, RELOAD_DURATION_MS, loaded);
    }

    @Override
    public String getPlayerSpriteKey() {
        return "player_shotgun";
    }

    @Override
    protected void spawnProjectiles(Player attacker, Consumer<Projectile> spawnProjectile) {
        double baseAngle = Math.atan2(attacker.getAimY(), attacker.getAimX());
        double startX = attacker.getCenterX();
        double startY = attacker.getCenterY();
        double step = PELLET_COUNT > 1 ? SPREAD_ANGLE_RAD / (PELLET_COUNT - 1) : 0.0;
        double startAngle = baseAngle - SPREAD_ANGLE_RAD / 2.0;

        for (int i = 0; i < PELLET_COUNT; i++) {
            double angle = startAngle + i * step;
            spawnProjectile.accept(new Projectile(
                    startX,
                    startY,
                    Math.cos(angle),
                    Math.sin(angle),
                    getBulletSpeed(),
                    getDamage(),
                    PELLET_SIZE,
                    Projectile.Kind.BULLET,
                    PELLET_MAX_DISTANCE
            ));
        }
    }
}
