package model.pickup;

import audio.SoundId;
import audio.SoundService;
import java.util.List;
import model.combatant.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;

/** A pickup stored inside a prop, with the prop as its interaction area. */
public record ContainerPickup(RoomProp prop, String openSpritePath, Pickup contents) implements Pickup {
    @Override
    public String prompt() {
        return contents.prompt();
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        Pickup remaining = contents.collect(player, weapons);
        if (remaining == contents) {
            return this;
        }
        SoundService.play(SoundId.INTERACT_CONTAINER_OPEN);
        return remaining == null ? null : new ContainerPickup(prop, openSpritePath, remaining);
    }

    public RoomProp openedProp() {
        return new RoomProp(openSpritePath, prop.x(), prop.y(), prop.width(), prop.height(), prop.solid());
    }
}
