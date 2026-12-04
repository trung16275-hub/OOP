package model.pickup;

import map.WorldMap;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;

import java.util.List;

public record BossKeyPickup(RoomProp prop, WorldMap world) implements Pickup {
    public static final int INFECTION_GAIN = 15;

    public BossKeyPickup(int x, int y, WorldMap world) {
        this(new RoomProp(switch (world.getTheme()) {
            case LEVEL_0_LOBBY -> "/pickups/key_floor1_keycard.png";
            case LEVEL_2_PIPEDREAM -> "/pickups/key_floor2_valve_brass.png";
            case LEVEL_3_OFFICE -> "/pickups/key_floor3_fuse_chip.png";
        }, x, y, 25, 24, false), world);
    }

    @Override
    public String prompt() {
        return world.getFloorLevel() == 2
                ? "Nhặt chìa khóa nhiễm độc · +" + INFECTION_GAIN + "% Infection"
                : "Nhặt chìa khóa phòng boss";
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        world.collectKey();
        if (world.getFloorLevel() == 2) {
            player.changeInfection(INFECTION_GAIN);
        }
        return null;
    }
}
