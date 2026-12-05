package model.weapon.melee;

import audio.SoundId;

/** Baseball bat melee weapon. */
public class Bat extends MeleeWeapon {
    private static final int DAMAGE = 15;
    private static final int HITBOX_WIDTH = 30;
    private static final int HITBOX_HEIGHT = 44;
    private static final int HITBOX_OVERLAP = 8;
    private static final long COOLDOWN_NANOS = 450_000_000L;

    public Bat() {
        super("Bat", DAMAGE, HITBOX_WIDTH, HITBOX_HEIGHT, HITBOX_OVERLAP,
                COOLDOWN_NANOS, SoundId.WEAPON_BAT_SWING, SoundId.WEAPON_BAT_HIT, "player_bat");
    }
}
