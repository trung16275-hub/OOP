package model.floor.darkness;

import map.Room;

import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Path2D;

/**
 * Raycast-occluded safe light region used during Floor 1 blackouts.
 * Both rendering and player safety checks share the exact same boundary polygon.
 */
public final class SafeZone {
    private static final int RAY_COUNT = 180;
    private static final double RAY_ANGLE_STEP = Math.PI * 2.0 / RAY_COUNT;
    private static final double RAY_MARCH_STEP = 1.0;

    private final double x;
    private final double y;
    private final double radius;
    private final Path2D boundary;

    public SafeZone(Room room, double x, double y, double radius) {
        this.x = x;
        this.y = y;
        this.radius = radius;
        this.boundary = buildBoundary(room);
    }

    private Path2D buildBoundary(Room room) {
        Path2D polygon = new Path2D.Double();
        Rectangle probe = new Rectangle(0, 0, 1, 1);
        int roomWidthPx = room.getWidth() * Room.TILE_SIZE;
        int roomHeightPx = room.getHeight() * Room.TILE_SIZE;

        for (int ray = 0; ray < RAY_COUNT; ray++) {
            double angle = ray * RAY_ANGLE_STEP;
            double dx = Math.cos(angle);
            double dy = Math.sin(angle);
            double distance = castRay(room, roomWidthPx, roomHeightPx, dx, dy, probe);
            double edgeX = x + dx * distance;
            double edgeY = y + dy * distance;
            if (ray == 0) {
                polygon.moveTo(edgeX, edgeY);
            } else {
                polygon.lineTo(edgeX, edgeY);
            }
        }
        polygon.closePath();
        return polygon;
    }

    private double castRay(Room room, int roomWidthPx, int roomHeightPx,
                           double dx, double dy, Rectangle probe) {
        double distance = 0;
        while (distance < radius) {
            double next = Math.min(radius, distance + RAY_MARCH_STEP);
            if (blocksLight(room, roomWidthPx, roomHeightPx, x + dx * next, y + dy * next, probe)) {
                break;
            }
            distance = next;
        }
        return distance;
    }

    private static boolean blocksLight(Room room, int roomWidthPx, int roomHeightPx,
                                       double px, double py, Rectangle probe) {
        if (px < 0 || py < 0 || px >= roomWidthPx || py >= roomHeightPx) {
            return true;
        }
        probe.setLocation((int) px, (int) py);
        return room.checkCollision(probe);
    }

    public boolean contains(double px, double py) {
        return boundary.contains(px, py);
    }

    public Shape getBoundary() {
        return new Path2D.Double(boundary);
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getRadius() {
        return radius;
    }
}
