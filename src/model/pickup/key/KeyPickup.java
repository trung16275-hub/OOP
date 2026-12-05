package model.pickup.key;

import audio.SoundId;
import audio.SoundService;
import model.pickup.Pickup;

import java.util.List;
import map.WorldMap;
import model.combatant.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;

public abstract class KeyPickup implements Pickup {
    protected final WorldMap world;
    protected RoomProp prop;
    private boolean collected;

    protected KeyPickup(RoomProp prop, WorldMap world) {
        this.prop = prop;
        this.world = world;
    }

    @Override
    public final RoomProp prop() {
        return prop;
    }

    protected final boolean isCollected() {
        return collected;
    }

    @Override
    public String prompt() {
        return "Nhặt chìa khóa phòng boss";
    }

    @Override
    public final Pickup collect(Player player, List<Weapon> weapons) {
        if (!collected) {
            if (!canCollect()) return this;
            collected = true;
            if (world.collectKey()) {
                SoundService.play(SoundId.WORLD_DOOR_UNLOCK);
            }
            onCollected(player);
        }
        return null;
    }

    protected boolean canCollect() {
        return true;
    }

    protected void onCollected(Player player) {
    }
}
