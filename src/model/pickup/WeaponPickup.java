package model.pickup;

import audio.SoundId;
import audio.SoundService;
import java.util.List;
import model.combatant.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;
import model.weapon.AlmondWater;

public record WeaponPickup(RoomProp prop, Weapon weapon) implements Pickup {
    public WeaponPickup(int x, int y, String spritePath, Weapon weapon) {
        this(new RoomProp(spritePath, x, y, 32, 32, false), weapon);
    }

    @Override
    public String prompt() {
        return weapon.getName();
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        Weapon collected = weapon;
        for (Weapon carried : weapons) {
            if (carried.tryStack(weapon)) {
                collected = carried;
                break;
            }
        }
        if (collected == weapon) {
            weapons.add(weapon);
        }
        if (player.getCurrentWeapon() == null && !(collected instanceof AlmondWater)) {
            player.equip(collected);
        }
        SoundService.play(SoundId.WEAPON_SWAP);
        return null;
    }
}
