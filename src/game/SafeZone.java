package game;

import map.Room;

import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Path2D;

public final class SafeZone {
    private final double x;
    private final double y;
    private final double radius;
    private final Path2D boundary = new Path2D.Double();

    public SafeZone(Room room, double x, double y, double radius) {
        this.x = x;
        this.y = y;
        this.radius = radius;
        // Cắt vùng sáng tại vật cản và dùng cùng biên để kiểm tra chân Player.
        for (int ray = 0; ray < 180; ray++) {
            double angle = ray * Math.PI / 90;
            double dx = Math.cos(angle), dy = Math.sin(angle);
            double distance = 0;
            while (distance < radius) {
                double next = Math.min(radius, distance + 1);
                if (blocksLight(room, x + dx * next, y + dy * next)) break;
                distance = next;
            }
            double edgeX = x + dx * distance, edgeY = y + dy * distance;
            if (ray == 0) boundary.moveTo(edgeX, edgeY);
            else boundary.lineTo(edgeX, edgeY);
        }
        boundary.closePath();
    }

    private static boolean blocksLight(Room room, double x, double y) {
        return x < 0 || y < 0 || x >= room.getWidth() * Room.TILE_SIZE || y >= room.getHeight() * Room.TILE_SIZE
                || room.checkCollision(new Rectangle((int) x, (int) y, 1, 1));
    }

    public boolean contains(double px, double py) { return boundary.contains(px, py); }
    public Shape getBoundary() { return new Path2D.Double(boundary); }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getRadius() { return radius; }
}
