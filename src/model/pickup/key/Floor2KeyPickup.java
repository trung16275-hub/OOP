package model.pickup.key;

import map.WorldMap;
import model.combatant.player.Player;
import model.prop.RoomProp;

public final class Floor2KeyPickup extends KeyPickup {
    public static final int INFECTION_GAIN = 15;

    public Floor2KeyPickup(int x, int y, WorldMap world) {
        super(new RoomProp("/pickups/keys/key_floor2_valve_brass.png", x, y, 25, 24, false), world);
    }

    @Override
    public String prompt() {
        return "Chìa khóa nhiễm độc · +" + INFECTION_GAIN + "% Infection";
    }

    @Override
    protected void onCollected(Player player) {
        player.changeInfection(INFECTION_GAIN);
    }
}
