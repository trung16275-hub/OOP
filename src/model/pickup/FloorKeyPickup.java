package model.pickup;

import map.WorldMap;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;

import java.util.List;

public record FloorKeyPickup(RoomProp prop, WorldMap objective) implements Pickup {
    public FloorKeyPickup(int x, int y, WorldMap objective) {
        this(new RoomProp("/pickups/key_floor1_keycard.png", x, y, 25, 17, false), objective);
    }

    @Override
    public String prompt() { return "Pick up keycard"; }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        objective.collectKey();
        return null;
    }
}
