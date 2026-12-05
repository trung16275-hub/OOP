package model.floor.experiment;

import map.FloorTheme;
import model.prop.RoomProp;

import java.awt.Rectangle;

/** Interactive terminal prop in the Floor 3 exit room where security keys are inserted. */
public final class ExitTerminal {
    public static final int KEYS_REQUIRED = FloorTheme.LEVEL_3_OFFICE.getKeysRequired();
    private static final int INTERACTION_REACH = 24;

    private final RoomProp prop;
    private int keysInserted;

    public ExitTerminal(RoomProp prop) {
        this.prop = prop;
    }

    public RoomProp getProp() {
        return prop;
    }

    public int getKeysInserted() {
        return keysInserted;
    }

    public boolean isUnlocked() {
        return keysInserted == KEYS_REQUIRED;
    }

    public boolean isNear(Rectangle playerBounds) {
        Rectangle range = prop.getBounds();
        range.grow(INTERACTION_REACH, INTERACTION_REACH);
        return range.intersects(playerBounds);
    }

    boolean canInsertKey(boolean carryingKey, Rectangle playerBounds) {
        return carryingKey && !isUnlocked() && isNear(playerBounds);
    }

    void insertKey() {
        keysInserted++;
    }
}
