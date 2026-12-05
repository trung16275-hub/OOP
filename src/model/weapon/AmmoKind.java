package model.weapon;

import audio.SoundId;

/**
 * Ammunition calibers and pickup metadata decoupled from world-pickup items.
 */
public enum AmmoKind {
    PISTOL("Pistol", "/pickups/ammor.png", 15, 32, 30, SoundId.WEAPON_PISTOL_SHOT),
    SHOTGUN("Shotgun", "/pickups/pickup_ammo_shells.png", 8, 26, 32, SoundId.WEAPON_SHOTGUN_SHOT),
    AK47("AK47", "/pickups/pickup_ammo_rifle.png", 30, 32, 30, SoundId.WEAPON_AK47_SHOT);

    private final String weaponName;
    private final String spritePath;
    private final int defaultRounds;
    private final int propWidth;
    private final int propHeight;
    private final SoundId shotSound;

    AmmoKind(String weaponName, String spritePath, int defaultRounds,
             int propWidth, int propHeight, SoundId shotSound) {
        this.weaponName = weaponName;
        this.spritePath = spritePath;
        this.defaultRounds = defaultRounds;
        this.propWidth = propWidth;
        this.propHeight = propHeight;
        this.shotSound = shotSound;
    }

    public String getWeaponName() {
        return weaponName;
    }

    public String getSpritePath() {
        return spritePath;
    }

    public int getDefaultRounds() {
        return defaultRounds;
    }

    public int getPropWidth() {
        return propWidth;
    }

    public int getPropHeight() {
        return propHeight;
    }

    public SoundId getShotSound() {
        return shotSound;
    }

    /** Returns the primary caliber associated with the given floor level (1-3). */
    public static AmmoKind forFloor(int floorLevel) {
        if (floorLevel == 2) {
            return SHOTGUN;
        }
        if (floorLevel == 3) {
            return AK47;
        }
        return PISTOL;
    }
}
