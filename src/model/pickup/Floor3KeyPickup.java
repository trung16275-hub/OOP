package model.pickup;

import audio.SoundId;
import audio.SoundService;
import game.ExperimentController;
import map.WorldMap;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;

import java.util.List;

public record Floor3KeyPickup(RoomProp prop, WorldMap world) implements Pickup {
    public Floor3KeyPickup(int x, int y, WorldMap world) {
        this(new RoomProp("/pickups/key_floor3_fuse_chip.png", x, y, 24, 24, false), world);
    }

    @Override
    public String prompt() {
        return "Nhặt khóa an ninh";
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        ExperimentController experiment = world.getExperiment();
        if (experiment == null || !experiment.tryCarryKey()) return this;
        SoundService.play(SoundId.INTERACT_PICKUP);
        return null;
    }
}
