package model.pickup;

import audio.SoundId;
import audio.SoundService;
import model.combatant.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;

import java.util.List;

public record AntidotePickup(RoomProp prop) implements Pickup {
    public static final int INFECTION_REDUCTION = 40;

    public AntidotePickup(int x, int y) {
        this(new RoomProp("/pickups/consumables/item_antidote.png", x, y, 24, 26, false));
    }

    @Override
    public String prompt() {
        return "Dùng thuốc giải · -" + INFECTION_REDUCTION + "% lây nhiễm";
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        if (player.getInfection() == 0) return this;
        player.changeInfection(-INFECTION_REDUCTION);
        SoundService.play(SoundId.WEAPON_ALMOND_WATER);
        return null;
    }
}
