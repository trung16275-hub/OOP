package model.pickup.key;

import audio.SoundId;
import audio.SoundService;
import model.floor.experiment.ExperimentController;
import map.WorldMap;
import model.combatant.player.Player;
import model.prop.RoomProp;

public final class Floor3KeyPickup extends KeyPickup {
    public Floor3KeyPickup(int x, int y, WorldMap world) {
        super(new RoomProp("/pickups/keys/key_floor3_fuse_chip.png", x, y, 25, 24, false), world);
    }

    @Override
    public String prompt() {
        return "Chìa khóa lối ra";
    }

    @Override
    protected boolean canCollect() {
        return !(world.getMechanic() instanceof ExperimentController experiment) || experiment.tryCarryKey();
    }

    @Override
    protected void onCollected(Player player) {
        if (world.getMechanic() instanceof ExperimentController) {
            SoundService.play(SoundId.INTERACT_PICKUP);
        }
    }
}
