package model.pickup;

import map.FloorTheme;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.AlmondWater;
import model.weapon.AmmoKind;
import model.weapon.Weapon;
import model.weapon.firearm.Ak47;
import model.weapon.firearm.Firearm;
import model.weapon.firearm.Pistol;
import model.weapon.firearm.Shotgun;
import model.weapon.melee.Bat;

import java.util.ArrayList;
import java.util.List;

/**
 * Factory for spawn-room weapon, ammo, and supply pickups across floors.
 */
public final class StartingLoadout {
    private static final int BAT_OFFSET_X = -56;
    private static final int BAT_OFFSET_Y = 10;
    private static final int AMMO_OFFSET_X = 8;
    private static final int AMMO_OFFSET_Y = -30;
    private static final int FIREARM_OFFSET_X = -64;
    private static final int FIREARM_OFFSET_Y = -64;
    private static final int SHOTGUN_OFFSET_Y = -48;
    private static final int FIREARM_SPRITE_SIZE = 48;
    private static final int AK47_SPRITE_HEIGHT = 18;
    private static final int PISTOL_SPRITE_WIDTH = 36;
    private static final int PISTOL_SPRITE_HEIGHT = 26;
    private static final int SHOTGUN_SPRITE_HEIGHT = 14;

    private StartingLoadout() {
    }

    /**
     * Returns the spawn-room pickups appropriate for the player's current arsenal and floor level.
     */
    public static List<Pickup> createFloorLoadout(Player player, List<Weapon> weapons, int floorLevel) {
        if (floorLevel == FloorTheme.LEVEL_0_LOBBY.getFloorLevel()) {
            Pickup almondWater = new WeaponPickup((int) player.getX() + 56, (int) player.getY() + 10,
                    AlmondWater.SPRITE_PATH, new AlmondWater(3));
            return hasWeapon(weapons, Bat.class) ? List.of(almondWater) : List.of(createBatPickup(player), almondWater);
        }
        if (floorLevel <= FloorTheme.LEVEL_0_LOBBY.getFloorLevel()) {
            return List.of();
        }
        if (!hasWeapon(weapons, Firearm.class)) {
            if (floorLevel == FloorTheme.LEVEL_3_OFFICE.getFloorLevel() && !hasWeapon(weapons, AlmondWater.class)) {
                List<Pickup> drops = new ArrayList<>(createFirearmPickups(player, floorLevel));
                drops.add(new WeaponPickup((int) player.getX() + 56, (int) player.getY() + 10,
                        AlmondWater.SPRITE_PATH, new AlmondWater(2)));
                return drops;
            }
            return createFirearmPickups(player, floorLevel);
        }
        if (floorLevel == FloorTheme.LEVEL_2_PIPEDREAM.getFloorLevel()) {
            AmmoPickup.Kind kind = hasWeapon(weapons, Shotgun.class)
                    ? AmmoPickup.Kind.SHOTGUN
                    : AmmoPickup.Kind.PISTOL;
            return List.of(createFloorAmmoPickup(player, kind));
        }
        if (floorLevel == FloorTheme.LEVEL_3_OFFICE.getFloorLevel()) {
            List<Pickup> drops = new ArrayList<>();
            AmmoPickup.Kind kind = hasWeapon(weapons, Ak47.class)
                    ? AmmoPickup.Kind.AK47
                    : (hasWeapon(weapons, Shotgun.class) ? AmmoPickup.Kind.SHOTGUN : AmmoPickup.Kind.PISTOL);
            drops.add(createFloorAmmoPickup(player, kind));
            if (!hasWeapon(weapons, AlmondWater.class)) {
                drops.add(new WeaponPickup((int) player.getX() + 56, (int) player.getY() + 10,
                        AlmondWater.SPRITE_PATH, new AlmondWater(2)));
            }
            return drops;
        }
        return List.of();
    }

    public static Pickup createBatPickup(Player player) {
        int x = (int) player.getX() + BAT_OFFSET_X;
        int y = (int) player.getY() + BAT_OFFSET_Y;
        return new WeaponPickup(x, y, "/pickups/weapon/item_baseball_bat.png", new Bat());
    }

    public static Pickup createFloorAmmoPickup(Player player, AmmoPickup.Kind kind) {
        int x = (int) player.getX() + player.getWidth() + AMMO_OFFSET_X;
        int y = (int) player.getY() + player.getHeight() + AMMO_OFFSET_Y;
        int rounds = switch (kind) {
            case PISTOL -> 12;
            case SHOTGUN -> 6;
            case AK47 -> 20;
        };
        return new AmmoPickup(x, y, rounds, kind);
    }

    public static List<Pickup> createFirearmPickups(Player player, int floorLevel) {
        AmmoPickup.Kind kind = AmmoPickup.Kind.forFloor(floorLevel);
        int x = (int) player.getX();
        int y = (int) player.getY();
        return List.of(
                createFirearmPickup(x, y, kind),
                createFloorAmmoPickup(player, kind)
        );
    }

    public static List<Pickup> createSpawnPickups(Player player) {
        int x = (int) player.getX();
        int y = (int) player.getY();
        int bottom = y + player.getHeight();
        return List.of(
                new LiquidPain(x + 19, bottom + 32),
                new BandagePickup(x - 38, bottom - 30),
                new KevlarArmorPickup(x + 19, y - 32)
        );
    }

    private static FirearmPickup createFirearmPickup(int playerX, int playerY, AmmoPickup.Kind kind) {
        return switch (kind) {
            case AK47 -> new FirearmPickup(
                    new RoomProp("/pickups/weapon/item_ak47.png",
                            playerX + FIREARM_OFFSET_X, playerY + SHOTGUN_OFFSET_Y,
                            FIREARM_SPRITE_SIZE, AK47_SPRITE_HEIGHT, false),
                    new Ak47(false));
            case SHOTGUN -> new FirearmPickup(
                    new RoomProp("/pickups/weapon/item_shotgun.png",
                            playerX + FIREARM_OFFSET_X, playerY + SHOTGUN_OFFSET_Y,
                            FIREARM_SPRITE_SIZE, SHOTGUN_SPRITE_HEIGHT, false),
                    new Shotgun(false));
            default -> new FirearmPickup(
                    new RoomProp("/pickups/weapon/item_pistol.png",
                            playerX + FIREARM_OFFSET_X, playerY + SHOTGUN_OFFSET_Y,
                            PISTOL_SPRITE_WIDTH, PISTOL_SPRITE_HEIGHT, false),
                    new Pistol(false));
        };
    }

    private static boolean hasWeapon(List<Weapon> weapons, Class<? extends Weapon> weaponType) {
        return weapons != null && weapons.stream().anyMatch(weaponType::isInstance);
    }
}
