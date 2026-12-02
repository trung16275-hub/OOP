package game;

import java.util.ArrayList;
import java.util.List;
import model.player.Player;
import model.pickup.AmmoPickup;
import model.pickup.BandagePickup;
import model.pickup.FirearmPickup;
import model.pickup.KevlarArmorPickup;
import model.pickup.LiquidPain;
import model.pickup.Pickup;
import model.prop.RoomProp;
import model.pickup.WeaponPickup;
import model.weapon.Weapon;
import model.weapon.firearm.Ak47;
import model.weapon.firearm.Firearm;
import model.weapon.firearm.Pistol;
import model.weapon.melee.Bat;

public final class StartingLoadout {
    private StartingLoadout() {
    }

    public static List<Weapon> createWeapons() {
        return new ArrayList<>(List.of(new Bat()));
    }

    public static List<Pickup> createFirearmPickups(Player player, int floorLevel) {
        AmmoPickup.Kind kind = AmmoPickup.Kind.forFloor(floorLevel);
        boolean rifle = kind == AmmoPickup.Kind.AK47;
        Firearm firearm = rifle ? new Ak47(false) : new Pistol(false);
        String sprite = rifle ? "/pickups/ak47.png" : "/pickups/pistol.png";
        int x = (int) player.getX();
        int y = (int) player.getY();
        return List.of(
                new FirearmPickup(new RoomProp(sprite, x - 64, y - 64, 48, 48, false), firearm),
                new AmmoPickup(x + player.getWidth() + 8, y + player.getHeight() - 30, kind)
        );
    }

    public static List<Pickup> createSpawnPickups(Player player) {
        int x = (int) player.getX();
        int y = (int) player.getY();
        int bottom = y + player.getHeight();
        return List.of(
                new LiquidPain(x + 19, bottom + 32),
                new BandagePickup(x - 38, bottom - 30),
                new KevlarArmorPickup(x + 19, y - 32),
                new WeaponPickup(x - 38, bottom + 16, "/pickups/weapon/item_baseball_bat.png", new Bat()),
                new WeaponPickup(x + player.getWidth() + 8, bottom + 16, "/pickups/weapon/item_ak47.png", new Ak47())
        );
    }
}
