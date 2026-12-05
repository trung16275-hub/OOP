package model.pickup;

import audio.SoundId;
import audio.SoundService;
import map.FloorTheme;
import model.prop.RoomProp;

import java.util.List;
import model.combatant.player.Player;
import model.weapon.Weapon;

/** An ammo box placed in a room. */
public record AmmoPickup(RoomProp prop, int rounds, Kind kind) implements Pickup {
    public enum Kind {
        PISTOL("Pistol", "/pickups/ammo/ammor.png", 15, 7, 32, 30),
        SHOTGUN("Shotgun", "/pickups/ammo/pickup_ammo_shells.png", 8, 4, 26, 32),
        AK47("AK47", "/pickups/ammo/pickup_ammo_rifle.png", 30, 15, 32, 30);

        private final String weaponName;
        private final String spritePath;
        private final int defaultRounds;
        private final int containerAmmoRounds;
        private final int propWidth;
        private final int propHeight;

        Kind(String weaponName, String spritePath, int defaultRounds, int containerAmmoRounds,
             int propWidth, int propHeight) {
            this.weaponName = weaponName;
            this.spritePath = spritePath;
            this.defaultRounds = defaultRounds;
            this.containerAmmoRounds = containerAmmoRounds;
            this.propWidth = propWidth;
            this.propHeight = propHeight;
        }

        public String spritePath() {
            return spritePath;
        }

        public int defaultRounds() {
            return defaultRounds;
        }

        public int containerAmmoRounds() {
            return containerAmmoRounds;
        }

        public int propWidth() {
            return propWidth;
        }

        public int propHeight() {
            return propHeight;
        }

        public static Kind forFloor(int floorLevel) {
            if (floorLevel == FloorTheme.LEVEL_2_PIPEDREAM.getFloorLevel()) {
                return SHOTGUN;
            }
            if (floorLevel == FloorTheme.LEVEL_3_OFFICE.getFloorLevel()) {
                return AK47;
            }
            return PISTOL;
        }
    }

    public static final int MAX_ROUNDS = 100;
    public static final String SPRITE_PATH = "/pickups/ammo/ammor.png";

    public AmmoPickup {
        if (rounds < 1 || rounds > MAX_ROUNDS) {
            throw new IllegalArgumentException("Ammo box must contain 1 to " + MAX_ROUNDS + " rounds.");
        }
    }

    public AmmoPickup(int x, int y, Kind kind) {
        this(x, y, kind.defaultRounds(), kind);
    }

    public AmmoPickup(int x, int y, int rounds, Kind kind) {
        this(new RoomProp(kind.spritePath(), x, y, kind.propWidth(), kind.propHeight(), false), rounds, kind);
    }

    @Override
    public String prompt() {
        return "Hộp đạn " + kind.weaponName + " · " + rounds + " viên";
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        int remaining = rounds;
        for (var weapon : weapons) {
            remaining -= weapon.addAmmo(kind, remaining);
            if (remaining == 0) break;
        }
        remaining -= player.stashAmmo(kind, remaining);
        if (remaining == rounds) return this;
        SoundService.play(SoundId.INTERACT_PICKUP);
        return remaining == 0 ? null : new AmmoPickup(prop, remaining, kind);
    }
}
