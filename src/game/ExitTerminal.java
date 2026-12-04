package game;

import model.prop.RoomProp;
import model.prop.SpecimenType;

import java.awt.Rectangle;

public final class ExitTerminal {
    public static final int KEYS_REQUIRED = SpecimenType.values().length;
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
