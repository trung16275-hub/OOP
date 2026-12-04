package model.pickup.key;

import map.WorldMap;
import model.prop.RoomProp;

public final class Floor3KeyPickup extends KeyPickup {
    public Floor3KeyPickup(int x, int y, WorldMap world) {
        super(new RoomProp("/pickups/key_floor3_fuse_chip.png", x, y, 25, 24, false), world);
    }
}
