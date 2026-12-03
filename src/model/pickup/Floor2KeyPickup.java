package model.pickup;

import map.WorldMap;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;

import java.util.List;

public record Floor2KeyPickup(RoomProp prop, WorldMap world) implements Pickup {
    public static final int INFECTION_GAIN = 15;

    public Floor2KeyPickup(int x, int y, WorldMap world) {
        this(new RoomProp("/pickups/key_floor2_valve_brass.png", x, y, 25, 24, false), world);
    }

    @Override
    public String prompt() {
        return "Nhặt chìa khóa nhiễm độc · +" + INFECTION_GAIN + "% Infection";
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        world.collectKey();
        player.changeInfection(INFECTION_GAIN);
        return null;
    }
}
