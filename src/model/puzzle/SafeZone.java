package model.puzzle;

import java.awt.Rectangle;

public record SafeZone(int x, int y, int radius, boolean active) {
    public boolean contains(Rectangle feet) {
        return active && Math.hypot(feet.getCenterX() - x, feet.getCenterY() - y) <= radius;
    }
}
