package model.pickup;

import audio.SoundId;
import audio.SoundService;
import model.prop.RoomProp;

import java.util.List;
import model.player.Player;
import model.weapon.Weapon;

public record LiquidPain(RoomProp prop) implements Pickup {
    public static final String DISPLAY_NAME = "Liquid Pain";
    public static final String SPRITE_PATH = "/pickups/buff_liquid_pain.png";
    public static final int HP_COST = 15;
    public static final double SPEED_MULTIPLIER = 1.35;
    public static final double ATTACK_RATE_MULTIPLIER = 1.35;
    public static final long DURATION_NANOS = 8_000_000_000L;

    public LiquidPain(int x, int y) {
        this(new RoomProp(SPRITE_PATH, x, y, 22, 34, false));
    }

    @Override
    public String prompt() {
        return DISPLAY_NAME + " · -" + HP_COST + " HP, +35% tốc & bắn (8s)";
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        if (player == null || player.getHp() <= HP_COST) {
            return this;
        }
        SoundService.play(SoundId.INTERACT_LIQUID_PAIN);
        player.takeDirectDamage(HP_COST);
        player.getMovementEffects().applyBuff(
                LiquidPain.class,
                SPEED_MULTIPLIER,
                ATTACK_RATE_MULTIPLIER,
                DURATION_NANOS
        );
        return null;
    }
}
