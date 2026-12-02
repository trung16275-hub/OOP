package model.pickup;

import audio.SoundId;
import audio.SoundService;
import map.FloorTheme;
import model.prop.RoomProp;

import java.util.List;
import model.player.Player;
import model.weapon.Weapon;

/** An ammo box placed in a room. */
public record AmmoPickup(RoomProp prop, int rounds, Kind kind) implements Pickup {
    public enum Kind {
        PISTOL("Pistol"),
        AK47("AK47");

        private final String weaponName;

        Kind(String weaponName) {
            this.weaponName = weaponName;
        }

        public static Kind forFloor(int floorLevel) {
            return floorLevel == FloorTheme.LEVEL_3_OFFICE.getFloorLevel() ? AK47 : PISTOL;
        }
    }

    public static final int MAX_ROUNDS = 100;
    public static final String SPRITE_PATH = "/pickups/ammor.png";

    public AmmoPickup {
        if (rounds < 1 || rounds > MAX_ROUNDS) {
            throw new IllegalArgumentException("Ammo box must contain 1 to 5 rounds.");
        }
    }

    public AmmoPickup(int x, int y, Kind kind) {
        this(new RoomProp(SPRITE_PATH, x, y, 32, 30, false), MAX_ROUNDS, kind);
    }

    @Override
    public String prompt() {
        return "Hộp đạn " + kind.weaponName + " · " + rounds + " viên";
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        for (var weapon : weapons) {
            int added = weapon.addAmmo(kind, rounds);
            if (added > 0) {
                SoundService.play(SoundId.INTERACT_PICKUP);
                return added == rounds ? null : new AmmoPickup(prop, rounds - added, kind);
            }
        }
        return this;
    }
}
