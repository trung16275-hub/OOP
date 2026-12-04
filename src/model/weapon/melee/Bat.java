package model.weapon.melee;

public class Bat extends MeleeWeapon {
    public Bat() {
        super("Bat", 15);
    }

    @Override
    public String getPlayerSpriteKey() {
        return "player_bat";
    }
}
