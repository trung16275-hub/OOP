package map.layout;

import map.Room;
import model.pickup.AmmoPickup;
import model.pickup.BandagePickup;
import model.pickup.ContainerPickup;
import model.pickup.KevlarArmorPickup;
import model.pickup.LiquidPain;
import model.pickup.NotePickup;
import model.pickup.Pickup;
import model.pickup.WeaponPickup;
import model.prop.RoomProp;
import model.weapon.AlmondWater;

import java.util.List;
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
        List<String> singleRoll = allowNotes ? List.of(rand.nextBoolean() ? "shift_log" : "lost_memo") : List.of();
        addContainerPickup(room, prop, openSpritePath, rand, ammoKind,
                allowNotes ? new java.util.ArrayList<>(singleRoll) : List.of(),
                ammoKind != AmmoPickup.Kind.PISTOL);
    }

    /**
     * Adds a searchable container pickup with deduplicated floor notes from {@code remainingNotes}
     * and optional rare stimulant / Almond Water drops.
     */
    public static void addContainerPickup(Room room, RoomProp prop, String openSpritePath,
                                          Random rand, AmmoPickup.Kind ammoKind,
                                          List<String> remainingNotes, boolean allowSpecials) {
        Pickup contents;
        if (remainingNotes != null && !remainingNotes.isEmpty() && rand.nextInt(5) == 0) {
            String noteId = remainingNotes.remove(0);
            String label = "lost_memo".equals(noteId) ? "Tờ nhắn để lại" : "Ghi chép ca trực";
            contents = new NotePickup(prop.x(), prop.y(), noteId, label);
        } else {
            int roll = rand.nextInt(100);
            if (roll < 50) {
                AmmoPickup.Kind droppedKind = pickContainerAmmoKind(ammoKind, rand);
                contents = new AmmoPickup(prop.x(), prop.y(), containerAmmoRounds(droppedKind), droppedKind);
            } else if (roll < 72) {
                contents = new BandagePickup(prop.x(), prop.y());
            } else if (roll < 88) {
                contents = new KevlarArmorPickup(prop.x(), prop.y());
            } else if (roll < 94) {
                if (allowSpecials) {
                    contents = new WeaponPickup(prop.x(), prop.y(), AlmondWater.SPRITE_PATH, new AlmondWater(1));
                } else {
                    AmmoPickup.Kind droppedKind = pickContainerAmmoKind(ammoKind, rand);
                    contents = new AmmoPickup(prop.x(), prop.y(), containerAmmoRounds(droppedKind), droppedKind);
                }
            } else {
                contents = allowSpecials
                        ? new LiquidPain(prop.x(), prop.y())
                        : new BandagePickup(prop.x(), prop.y());
            }
        }
        room.getPickups().add(new ContainerPickup(prop, openSpritePath, contents));
    }

    /** Halves rounds looted from containers relative to standard floor boxes while preserving drop odds. */
    public static int containerAmmoRounds(AmmoPickup.Kind kind) {
        return switch (kind) {
            case PISTOL -> 7;
            case SHOTGUN -> 4;
            case AK47 -> 15;
        };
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
