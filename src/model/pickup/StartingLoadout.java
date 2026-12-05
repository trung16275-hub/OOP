package model.pickup;

import map.FloorTheme;
import model.combatant.player.Player;
import model.weapon.Weapon;
import model.weapon.firearm.Ak47;
import model.weapon.melee.Bat;

import java.util.List;

/**
 * Factory for spawn-room weapon, ammo, and supply pickups across floors.
 */
public final class StartingLoadout {
    private static final int BAT_OFFSET_X = -56;
    private static final int BAT_OFFSET_Y = 10;
    private static final int AMMO_OFFSET_X = 8;
    private static final int AMMO_OFFSET_Y = -30;

    private StartingLoadout() {
    }

    /**
     * Returns the spawn-room pickups appropriate for the player's current arsenal and floor level.
     */
    public static List<Pickup> createFloorLoadout(Player player, List<Weapon> weapons, int floorLevel) {
        if (floorLevel == FloorTheme.LEVEL_0_LOBBY.getFloorLevel()) {
            return hasWeapon(weapons, Bat.class) ? List.of() : List.of(createBatPickup(player));
        }
        if (floorLevel == FloorTheme.LEVEL_2_PIPEDREAM.getFloorLevel()) {
            return List.of(createFloorAmmoPickup(player, AmmoPickup.Kind.SHOTGUN));
        }
        if (floorLevel == FloorTheme.LEVEL_3_OFFICE.getFloorLevel() && hasWeapon(weapons, Ak47.class)) {
            return List.of(createFloorAmmoPickup(player, AmmoPickup.Kind.AK47));
        }
        return List.of();
    }

    public static Pickup createBatPickup(Player player) {
        int x = (int) player.getX() + BAT_OFFSET_X;
        int y = (int) player.getY() + BAT_OFFSET_Y;
        return new WeaponPickup(x, y, "/pickups/weapons/item_baseball_bat.png", new Bat());
    }

    public static Pickup createFloorAmmoPickup(Player player, AmmoPickup.Kind kind) {
        int x = (int) player.getX() + player.getWidth() + AMMO_OFFSET_X;
        int y = (int) player.getY() + player.getHeight() + AMMO_OFFSET_Y;
        return new AmmoPickup(x, y, kind);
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

    private static boolean hasWeapon(List<Weapon> weapons, Class<? extends Weapon> weaponType) {
        return weapons != null && weapons.stream().anyMatch(weaponType::isInstance);
    }
}
