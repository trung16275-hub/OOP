package model.player;

import java.awt.Rectangle;

/**
 * Defines a sprite-relative axis-aligned box that mirrors horizontally when the
 * entity faces left.
 */
public final class RelativeBox {
    private final int offsetX;
    private final int offsetY;
    private final int width;
    private final int height;

    /**
     * Creates a relative bounding box from non-negative offsets and positive dimensions.
     *
     * @param offsetX horizontal offset from sprite left when facing right
     * @param offsetY vertical offset from sprite top
     * @param width   box width in pixels
     * @param height  box height in pixels
     */
    public RelativeBox(int offsetX, int offsetY, int width, int height) {
        if (offsetX < 0 || offsetY < 0 || width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Box offsets must be non-negative and dimensions positive.");
        }
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.width = width;
        this.height = height;
    }

    /**
     * Computes world-space bounds for the given sprite origin and facing direction.
     *
     * @param originX     sprite left coordinate
     * @param originY     sprite top coordinate
     * @param spriteWidth sprite width used for horizontal mirroring
     * @param facingLeft  whether the sprite faces left
     * @return mirrored world-space bounds
     */
    public Rectangle getBounds(double originX, double originY, int spriteWidth, boolean facingLeft) {
        int horizontalOffset = facingLeft ? spriteWidth - offsetX - width : offsetX;
        return new Rectangle(
                (int) Math.round(originX + horizontalOffset),
                (int) Math.round(originY + offsetY),
                width,
                height
        );
    }
}
