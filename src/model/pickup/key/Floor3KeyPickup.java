package model.pickup.key;

import java.util.List;
import map.WorldMap;
import model.floor.experiment.ExperimentController;
import model.player.Player;
import model.prop.RoomProp;

public final class Floor3KeyPickup extends KeyPickup {
    public Floor3KeyPickup(int x, int y, WorldMap world) {
        super(new RoomProp("/pickups/key_floor3_fuse_chip.png", x, y, 25, 24, false), world);
    }

    @Override
    protected boolean canCollect() {
        return !(world.getMechanic() instanceof ExperimentController experiment) || experiment.tryCarryKey();
    }
}
