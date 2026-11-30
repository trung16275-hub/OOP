package model.prop;

import java.awt.Rectangle;

/** An object placed at a pixel position within a room. */
public record RoomProp(String spriteKey, int x, int y,
                   int width, int height, boolean solid) {

    private static final float COLLISION_INSET_X_RATIO = 0.14f;
    private static final float COLLISION_HEIGHT_RATIO = 0.60f;
    private static final float COLLISION_BOTTOM_TRIM_RATIO = 0.05f;

    public Rectangle getBounds() {
        return new Rectangle(x, y, width, height);
    }

    /** Returns a smaller footprint at the base of the prop for top-down 2.5D collision. */
    public Rectangle getCollisionBounds() {
        int insetX = Math.round(width * COLLISION_INSET_X_RATIO);
        int colW = Math.max(1, width - insetX * 2);
        int colH = Math.max(1, Math.round(height * COLLISION_HEIGHT_RATIO));
        int trimBottom = Math.round(height * COLLISION_BOTTOM_TRIM_RATIO);
        int colX = x + (width - colW) / 2;
        int colY = y + height - colH - trimBottom;
        return new Rectangle(colX, colY, colW, colH);
    }
}
