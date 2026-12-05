package model.combatant.enemy.creep;

import map.Room;
import model.combatant.enemy.Enemy;
import model.pickup.Pickup;
import model.pickup.WeaponPickup;
import model.weapon.AlmondWater;

import java.awt.Point;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public abstract class Creep extends Enemy {
    private static final long STAGGER_DURATION_NANOS = 100_000_000L;
    private static final long STAGGER_COOLDOWN_NANOS = 400_000_000L;
    private static final double ALMOND_WATER_DROP_CHANCE = 0.15;

    private long lastStaggerTime = System.nanoTime() - STAGGER_COOLDOWN_NANOS;

    protected Creep(String name, int maxHp, int speed, int damage, double detectionRange, double hitboxRadius) {
        super(name, maxHp, speed, damage, detectionRange, hitboxRadius);
    }

    @Override
    protected final void onDamaged() {
        long now = System.nanoTime();
        if (!isDead() && now - lastStaggerTime >= STAGGER_COOLDOWN_NANOS) {
            lastStaggerTime = now;
        }
    }

    public final boolean isStaggered() {
        return !isDead() && System.nanoTime() - lastStaggerTime < STAGGER_DURATION_NANOS;
    }

    @Override
    public List<Pickup> createDeathDrops(Room room) {
        return rollAlmondWaterDrop(this, room);
    }

    static List<Pickup> rollAlmondWaterDrop(Enemy enemy, Room room) {
        if (room == null || room.getRoomType() == Room.RoomType.BOSS
                || ThreadLocalRandom.current().nextDouble() >= ALMOND_WATER_DROP_CHANCE) {
            return List.of();
        }
        Point spot = room.findDropPosition(enemy.getCenterX(), enemy.getCenterY(), 32, 32, false);
        return List.of(new WeaponPickup(spot.x, spot.y, AlmondWater.SPRITE_PATH, new AlmondWater(1)));
    }
}
