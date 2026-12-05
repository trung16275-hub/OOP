package model.pickup;

import audio.SoundId;
import audio.SoundService;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;
import model.weapon.firearm.Firearm;

import java.util.List;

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
        return collectWeapon(this, player, weapons, weapon, false);
    }

    /**
     * Unified weapon pickup handler: stacks onto compatible owned weapons,
     * prevents duplicate non-stacking weapons, and handles equipping &amp; audio.
     */
    static Pickup collectWeapon(Pickup self, Player player, List<Weapon> weapons,
                                Weapon incoming, boolean alwaysEquip) {
        Weapon collected = incoming;
        for (Weapon carried : weapons) {
            if (carried.tryStack(incoming)) {
                collected = carried;
                break;
            }
            if (carried.getClass() == incoming.getClass()) {
                // Non-stacking weapon of the same type already owned: do not duplicate in inventory.
                return self;
            }
        }
        if (collected == incoming) {
            weapons.add(incoming);
        }
        if (collected instanceof Firearm firearm && player != null) {
            int stashed = player.consumeStashedAmmo(firearm.getAmmoKind());
            if (stashed > 0) {
                firearm.addAmmo(stashed);
            }
        }
        if (alwaysEquip || player.getCurrentWeapon() == null) {
            player.equip(collected);
            if (alwaysEquip) {
                player.stopAttackAnimation();
            }
        }
        SoundService.play(SoundId.WEAPON_SWAP);
        return null;
    }
}
