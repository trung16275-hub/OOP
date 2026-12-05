package model.floor.experiment;

import map.Room;
import model.prop.RoomProp;

/** Glass containment tank linking a room prop with its specimen identity and release state. */
public final class SpecimenContainer {
    private static final String BROKEN_SPRITE = "/floors/floor3/specimens/broken_container.gif";

    private final SpecimenType type;
    private RoomProp prop;
    private boolean broken;

    public SpecimenContainer(SpecimenType type, RoomProp prop) {
        this.type = type;
        this.prop = prop;
    }

    public SpecimenType getType() {
        return type;
    }

    public RoomProp getProp() {
        return prop;
    }

    public boolean isBroken() {
        return broken;
    }

    /** Transitions the tank prop in the given room to its broken GIF state. */
    public void release(Room room) {
        if (broken) {
            return;
        }
        broken = true;
        RoomProp brokenProp = new RoomProp(
                BROKEN_SPRITE, prop.x(), prop.y(), prop.width(), prop.height(), prop.solid());
        if (room != null) {
            room.replaceProp(prop, brokenProp);
        }
        prop = brokenProp;
    }
}
