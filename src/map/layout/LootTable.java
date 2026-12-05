package map.layout;

import map.Room;
import model.pickup.AmmoPickup;
import model.pickup.BandagePickup;
import model.pickup.ContainerPickup;
import model.pickup.KevlarArmorPickup;
import model.pickup.NotePickup;
import model.pickup.Pickup;
import model.prop.RoomProp;

import java.util.Random;

/**
 * Supplies searchable container loot tables and weighted ammo selection for room props.
 */
public final class LootTable {

    private LootTable() {
    }

    /** Adds a searchable container pickup (including optional lore notes) backed by {@code prop}. */
    public static void addContainerPickup(Room room, RoomProp prop, String openSpritePath,
                                          Random rand, AmmoPickup.Kind ammoKind) {
        addContainerPickup(room, prop, openSpritePath, rand, ammoKind, true);
    }

    /** Adds a searchable container pickup backed by {@code prop} with configurable note drops. */
    public static void addContainerPickup(Room room, RoomProp prop, String openSpritePath,
                                          Random rand, AmmoPickup.Kind ammoKind, boolean allowNotes) {
        Pickup contents = switch (rand.nextInt(4)) {
            case 0 -> new AmmoPickup(prop.x(), prop.y(), pickContainerAmmoKind(ammoKind, rand));
            case 1 -> new BandagePickup(prop.x(), prop.y());
            case 2 -> new KevlarArmorPickup(prop.x(), prop.y());
            default -> {
                if (!allowNotes) {
                    yield new AmmoPickup(prop.x(), prop.y(), pickContainerAmmoKind(ammoKind, rand));
                }
                yield rand.nextBoolean()
                        ? new NotePickup(prop.x(), prop.y(), "shift_log", "Ghi chép ca trực")
                        : new NotePickup(prop.x(), prop.y(), "lost_memo", "Tờ nhắn để lại");
            }
        };
        room.getPickups().add(new ContainerPickup(prop, openSpritePath, contents));
    }

    /** Picks floor-appropriate ammo with weighted fallback to sidearm/shotgun calibers. */
    public static AmmoPickup.Kind pickContainerAmmoKind(AmmoPickup.Kind primaryKind, Random rand) {
        int roll = rand.nextInt(100);
        if (primaryKind == AmmoPickup.Kind.SHOTGUN) {
            return roll < 60 ? AmmoPickup.Kind.SHOTGUN : AmmoPickup.Kind.PISTOL;
        }
        if (primaryKind == AmmoPickup.Kind.AK47) {
            if (roll < 60) {
                return AmmoPickup.Kind.AK47;
            }
            return roll < 85 ? AmmoPickup.Kind.SHOTGUN : AmmoPickup.Kind.PISTOL;
        }
        return primaryKind;
    }
}
