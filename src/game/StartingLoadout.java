package game;

import java.util.ArrayList;
import java.util.List;
import model.player.Player;
import model.pickup.AmmoPickup;
import model.pickup.BandagePickup;
import model.pickup.KevlarArmorPickup;
import model.pickup.LiquidPain;
import model.pickup.Pickup;
import model.weapon.Ak47;
import model.weapon.Bat;
import model.weapon.Firearm;
import model.weapon.Pistol;
import model.weapon.Weapon;

public final class StartingLoadout {
    private StartingLoadout() {
    }

    /** The first weapon is equipped when a new game starts. */
    public static List<Weapon> createWeapons() {
        return new ArrayList<>(List.of(createFirearm(1), new Bat()));
    }

    public static Firearm createFirearm(int floorLevel) {
        return AmmoPickup.Kind.forFloor(floorLevel) == AmmoPickup.Kind.AK47 ? new Ak47() : new Pistol();
    }

    public static List<Pickup> createSpawnPickups(Player player) {
        int x = (int) player.getX();
        int y = (int) player.getY();
        int bottom = y + player.getHeight();
        return List.of(
                new AmmoPickup(x + player.getWidth() + 8, bottom - 30, AmmoPickup.Kind.PISTOL),
                new LiquidPain(x + 19, bottom + 32),
                new BandagePickup(x - 38, bottom - 30),
                new KevlarArmorPickup(x + 19, y - 32)
        );
    }
}
