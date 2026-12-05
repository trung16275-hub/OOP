package model.weapon.firearm;

import model.weapon.AmmoKind;

public class Ak47 extends Firearm {
    private static final int DAMAGE = 13;
    private static final int MAGAZINE_SIZE = 30;
    private static final long SHOT_INTERVAL_MS = 155;
    private static final long RELOAD_DURATION_MS = 1000;
    private static final double BULLET_SPEED_PIXELS_PER_TICK = 12.5;

    public Ak47() {
        this(true);
    }

    public Ak47(boolean loaded) {
        super("AK47", DAMAGE, AmmoKind.AK47, SHOT_INTERVAL_MS, BULLET_SPEED_PIXELS_PER_TICK,
                MAGAZINE_SIZE, RELOAD_DURATION_MS, loaded);
    }

    @Override
    public String getPlayerSpriteKey() {
        return "player_ak47";
    }
}
