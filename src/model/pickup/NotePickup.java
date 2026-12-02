package model.pickup;

import java.util.List;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;

public record NotePickup(RoomProp prop, String noteId, String prompt) implements Pickup {
    public NotePickup(int x, int y, String noteId, String prompt) {
        this(new RoomProp("/floor3/props/clutter_scattered_documents.png", x, y, 36, 24, false),
                noteId, prompt);
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        return null;
    }
}
