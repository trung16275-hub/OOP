package model.pickup;

import audio.SoundId;
import audio.SoundService;
import java.util.List;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;

public record NotePickup(RoomProp prop, String noteId, String prompt, boolean staysOnFloor) implements Pickup {
    public NotePickup(RoomProp prop, String noteId, String prompt) {
        this(prop, noteId, prompt, false);
    }

    public NotePickup(int x, int y, String noteId, String prompt) {
        this(x, y, noteId, prompt, false);
    }

    public NotePickup(int x, int y, String noteId, String prompt, boolean staysOnFloor) {
        this(new RoomProp("/floor3/props/clutter_scattered_documents.png", x, y, 36, 24, false),
                noteId, prompt, staysOnFloor);
    }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        SoundService.play(SoundId.INTERACT_NOTE_OPEN);
<<<<<<< HEAD
        return staysOnFloor ? this : null;
=======
        return this;
>>>>>>> origin/floor1_ver2
    }
}
