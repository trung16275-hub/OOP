package model.pickup;

import audio.SoundId;
import audio.SoundService;
import java.util.List;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;
import model.weapon.firearm.Firearm;
import model.weapon.firearm.Pistol;

public record FirearmPickup(RoomProp prop, Firearm firearm) implements Pickup {
    @Override
    public String prompt() {
        return "Nhặt " + firearm.getName();
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        Firearm equipped = firearm;
        for (Weapon existing : weapons) {
            if (existing.getClass() == firearm.getClass() && existing instanceof Firearm owned) {
                int rounds = firearm.getTotalAmmo();
                if (rounds > 0) {
                    owned.addAmmo(rounds);
                }
                equipped = owned;
                break;
            }
        }
        if (!(equipped instanceof Pistol)) {
            Firearm retained = equipped;
            weapons.removeIf(weapon -> weapon instanceof Firearm && !(weapon instanceof Pistol)
                    && weapon != retained);
        }
        if (!weapons.contains(equipped)) {
            weapons.add(equipped);
        }
        player.equip(equipped);
        player.stopAttackAnimation();
        SoundService.play(SoundId.WEAPON_SWAP);
        return null;
    }
}
