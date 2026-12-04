package model.weapon.firearm;

import model.pickup.AmmoPickup;

public class Pistol extends Firearm {
    private static final int DAMAGE = 15;
    private static final int MAGAZINE_SIZE = 15;
    private static final long SHOT_INTERVAL_MS = 300;
    private static final long RELOAD_DURATION_MS = 850;
    private static final double BULLET_SPEED_PIXELS_PER_TICK = 10.0;

    public Pistol() {
        this(true);
    }

    public Pistol(boolean loaded) {
        super("Pistol", DAMAGE, AmmoPickup.Kind.PISTOL, SHOT_INTERVAL_MS, BULLET_SPEED_PIXELS_PER_TICK,
                MAGAZINE_SIZE, RELOAD_DURATION_MS, loaded);
    }

    @Override
    public String getPlayerSpriteKey() {
        return "player_pistol";
    }
}
