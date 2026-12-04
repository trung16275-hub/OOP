package model.pickup;

import audio.SoundId;
import audio.SoundService;
import java.util.List;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;
import model.weapon.firearm.Firearm;

public record FirearmPickup(RoomProp prop, Firearm firearm) implements Pickup {
    @Override
    public String prompt() {
        return "Nhặt " + firearm.getName();
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        for (Weapon existing : weapons) {
            if (existing.getClass() == firearm.getClass() && existing instanceof Firearm owned) {
                int rounds = firearm.getTotalAmmo();
                if (rounds > 0) {
                    owned.addAmmo(rounds);
                }
                player.equip(owned);
                player.stopAttackAnimation();
                SoundService.play(SoundId.WEAPON_SWAP);
                return null;
            }
        }
        weapons.add(firearm);
        player.equip(firearm);
        player.stopAttackAnimation();
        SoundService.play(SoundId.WEAPON_SWAP);
        return null;
    }
}
