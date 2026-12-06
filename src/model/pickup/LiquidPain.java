package model.pickup;

import audio.SoundId;
import audio.SoundService;
import model.prop.RoomProp;

import java.util.List;
import model.combatant.player.Player;
import model.weapon.Weapon;

public record LiquidPain(RoomProp prop) implements Pickup {
    public static final String DISPLAY_NAME = "Liquid Pain";
    public static final String SPRITE_PATH = "/pickups/consumables/buff_liquid_pain.png";
    public static final int HP_COST = 15;
    public static final double DAMAGE_TAKEN_MULTIPLIER = 0.70;
    public static final long BUFF_DURATION_NANOS = 60_000_000_000L;

    public LiquidPain(int x, int y) {
        this(new RoomProp(SPRITE_PATH, x, y, 22, 34, false));
    }

    @Override
    public String prompt() {
        return DISPLAY_NAME + " · -" + HP_COST + " HP · -30% sát thương (60s)";
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        SoundService.play(SoundId.INTERACT_LIQUID_PAIN);
        player.takeDirectDamage(HP_COST);
        if (!player.isDead()) {
            player.applyDamageReductionBuff(DAMAGE_TAKEN_MULTIPLIER, BUFF_DURATION_NANOS);
        }
        return null;
    }
}
