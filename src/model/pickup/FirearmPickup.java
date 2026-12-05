package model.pickup;

import audio.SoundId;
import audio.SoundService;
import java.util.List;
import java.util.Iterator;
import model.combatant.player.Player;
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
                player.stashAmmo(firearm.getAmmoKind(), rounds - owned.addAmmo(rounds));
                equipped = owned;
                break;
            }
        }
        if (!(equipped instanceof Pistol)) {
            Iterator<Weapon> iterator = weapons.iterator();
            while (iterator.hasNext()) {
                if (iterator.next() instanceof Firearm old && !(old instanceof Pistol) && old != equipped) {
                    player.stashAmmo(old.getAmmoKind(), old.getTotalAmmo());
                    iterator.remove();
                }
            }
        }
        if (!weapons.contains(equipped)) {
            weapons.add(equipped);
        }
        player.transferStashedAmmo(equipped);
        player.equip(equipped);
        player.stopAttackAnimation();
        SoundService.play(SoundId.WEAPON_SWAP);
        return null;
    }
}
