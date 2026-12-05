package model.pickup;

import model.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;
import model.weapon.firearm.Firearm;

import java.util.List;

public record FirearmPickup(RoomProp prop, Firearm firearm) implements Pickup {
    @Override
    public String prompt() {
        return "Nhặt " + firearm.getName();
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        return WeaponPickup.collectWeapon(this, player, weapons, firearm, true);
    }
}
