package model.pickup;

import audio.SoundId;
import audio.SoundService;
import model.prop.RoomProp;
import model.player.Player;
import model.weapon.AmmoKind;
import model.weapon.Weapon;

import java.util.List;

/** An ammo box placed in a room. */
public record AmmoPickup(RoomProp prop, int rounds, Kind kind) implements Pickup {
    public enum Kind {
        PISTOL(AmmoKind.PISTOL),
        SHOTGUN(AmmoKind.SHOTGUN),
        AK47(AmmoKind.AK47);

        private final AmmoKind ammoKind;

        Kind(AmmoKind ammoKind) {
            this.ammoKind = ammoKind;
        }

        public AmmoKind toAmmoKind() {
            return ammoKind;
        }

        public String spritePath() {
            return ammoKind.getSpritePath();
        }

        public int defaultRounds() {
            return ammoKind.getDefaultRounds();
        }

        public int propWidth() {
            return ammoKind.getPropWidth();
        }

        public int propHeight() {
            return ammoKind.getPropHeight();
        }

        public static Kind forFloor(int floorLevel) {
            return fromAmmoKind(AmmoKind.forFloor(floorLevel));
        }

        public static Kind fromAmmoKind(AmmoKind kind) {
            return switch (kind) {
                case PISTOL -> PISTOL;
                case SHOTGUN -> SHOTGUN;
                case AK47 -> AK47;
            };
        }
    }

    public static final int MAX_ROUNDS = 100;
    public static final String SPRITE_PATH = "/pickups/ammor.png";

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
        return "Hộp đạn " + kind.toAmmoKind().getWeaponName() + " · " + rounds + " viên";
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        AmmoKind targetKind = kind.toAmmoKind();
        for (var weapon : weapons) {
            int added = weapon.addAmmo(targetKind, rounds);
            if (added > 0) {
                SoundService.play(SoundId.INTERACT_PICKUP);
                return added == rounds ? null : new AmmoPickup(prop, rounds - added, kind);
            }
        }
        int stashed = player != null ? player.addStashedAmmo(targetKind, rounds) : 0;
        if (stashed > 0) {
            SoundService.play(SoundId.INTERACT_PICKUP);
            return stashed == rounds ? null : new AmmoPickup(prop, rounds - stashed, kind);
        }
        return this;
    }
}
