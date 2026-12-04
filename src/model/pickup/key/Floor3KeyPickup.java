package model.pickup.key;

import audio.SoundId;
import audio.SoundService;
import game.ExperimentController;
import map.WorldMap;
import model.player.Player;
import model.prop.RoomProp;

public final class Floor3KeyPickup extends KeyPickup {
    public Floor3KeyPickup(int x, int y, WorldMap world) {
        super(new RoomProp("/pickups/key_floor3_fuse_chip.png", x, y, 25, 24, false), world);
    }

    @Override
    protected boolean canCollect() {
        ExperimentController experiment = world.getExperiment();
        return experiment == null || experiment.tryCarryKey();
    }

    @Override
    protected void onCollected(Player player) {
        if (world.getExperiment() != null) {
            SoundService.play(SoundId.INTERACT_PICKUP);
        }
    }
}
