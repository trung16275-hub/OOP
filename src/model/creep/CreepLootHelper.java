package model.creep;

import map.Room;
import model.pickup.AmmoPickup;
import model.pickup.BandagePickup;
import model.pickup.KevlarArmorPickup;
import model.pickup.Pickup;
import model.pickup.WeaponPickup;
import model.weapon.AlmondWater;

import java.awt.Point;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiFunction;

/**
 * Shared combat death-drop tables across creep tiers to keep combat encounters
 * resource-sustainable without flooding supplies.
 */
final class CreepLootHelper {

    private CreepLootHelper() {
    }

    static List<Pickup> createDrops(Creep source, Room room, Creep.LootTier tier, AmmoPickup.Kind primaryKind) {
        return createDrops(source, room, tier, primaryKind, ThreadLocalRandom.current());
    }

    static List<Pickup> createDrops(Creep source, Room room, Creep.LootTier tier,
                                    AmmoPickup.Kind primaryKind, Random rng) {
        if (source == null || tier == null || tier == Creep.LootTier.NONE || rng == null) {
            return List.of();
        }
        int roll = rng.nextInt(100);
        if (tier == Creep.LootTier.HEAVY) {
            if (roll < 55) {
                return List.of(spawnAmmoDrop(source, room, primaryKind, rng, true));
            }
            if (roll < 73) {
                return List.of(spawnDropAt(source, room, 32, 30, KevlarArmorPickup::new));
            }
            if (roll < 88) {
                return List.of(spawnDropAt(source, room, 32, 30, BandagePickup::new));
            }
            return List.of();
        }

        if (roll < 45) {
            return List.of(spawnAmmoDrop(source, room, primaryKind, rng, false));
        }
        if (roll < 67) {
            return List.of(spawnDropAt(source, room, 32, 30, BandagePickup::new));
        }
        if (roll < 75) {
            return List.of(spawnDropAt(source, room, 32, 32,
                    (x, y) -> new WeaponPickup(x, y, AlmondWater.SPRITE_PATH, new AlmondWater(1))));
        }
        return List.of();
    }

    private static Pickup spawnAmmoDrop(Creep source, Room room, AmmoPickup.Kind primaryKind,
                                        Random rng, boolean heavyTier) {
        AmmoPickup.Kind chosen = pickCombatAmmoKind(primaryKind, rng);
        int rounds = switch (chosen) {
            case PISTOL -> (heavyTier ? 6 : 5) + rng.nextInt(4);
            case SHOTGUN -> (heavyTier ? 4 : 3) + rng.nextInt(2);
            case AK47 -> (heavyTier ? 10 : 8) + rng.nextInt(5);
        };
        return spawnDropAt(source, room, chosen.propWidth(), chosen.propHeight(),
                (x, y) -> new AmmoPickup(x, y, rounds, chosen));
    }

    private static AmmoPickup.Kind pickCombatAmmoKind(AmmoPickup.Kind primaryKind, Random rng) {
        if (primaryKind == null || primaryKind == AmmoPickup.Kind.PISTOL) {
            return AmmoPickup.Kind.PISTOL;
        }
        int roll = rng.nextInt(100);
        if (primaryKind == AmmoPickup.Kind.SHOTGUN) {
            return roll < 70 ? AmmoPickup.Kind.SHOTGUN : AmmoPickup.Kind.PISTOL;
        }
        if (roll < 70) {
            return AmmoPickup.Kind.AK47;
        }
        return roll < 90 ? AmmoPickup.Kind.SHOTGUN : AmmoPickup.Kind.PISTOL;
    }

    private static Pickup spawnDropAt(Creep source, Room room, int w, int h,
                                      BiFunction<Integer, Integer, Pickup> factory) {
        Point spot = room != null
                ? room.findDropPosition(source.getCenterX(), source.getCenterY(), w, h, false)
                : new Point((int) Math.round(source.getCenterX() - w / 2.0),
                        (int) Math.round(source.getCenterY() - h / 2.0));
        return factory.apply(spot.x, spot.y);
    }
}
