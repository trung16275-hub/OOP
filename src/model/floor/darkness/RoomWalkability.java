package model.floor.darkness;

import map.Direction;
import map.Room;
import model.combatant.player.Player;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * Package-private walkability helper shared by darkness safe-zone checks and key relocation.
 * Uses full movement-hitbox BFS so paths correctly respect walls, props, and pillars.
 */
final class RoomWalkability {
    private static final int STEP_PIXELS = 8;

    private RoomWalkability() {
    }

    static Rectangle getDoorMovementBounds(Room room, Direction direction, Player player) {
        Point spawn = room.getDoorSpawnPosition(direction);
        Rectangle feet = player.getMovementBounds();
        feet.translate(
                spawn.x - (int) Math.round(player.getX()),
                spawn.y - (int) Math.round(player.getY())
        );
        return feet;
    }

    static Map<Point, Integer> findWalkablePoints(Room room, Rectangle feet, int maxDistance) {
        Map<Point, Integer> distances = new HashMap<>();
        if (room.checkCollision(feet)) {
            return distances;
        }

        int roomWidthPx = room.getWidth() * Room.TILE_SIZE;
        int roomHeightPx = room.getHeight() * Room.TILE_SIZE;
        Point start = new Point((int) feet.getCenterX(), (int) feet.getCenterY());
        ArrayDeque<Point> queue = new ArrayDeque<>();
        queue.add(start);
        distances.put(start, 0);

        Rectangle probe = new Rectangle(feet);
        while (!queue.isEmpty()) {
            Point current = queue.remove();
            int nextDistance = distances.get(current) + STEP_PIXELS;
            if (nextDistance > maxDistance) {
                continue;
            }
            for (Direction direction : Direction.values()) {
                Point next = new Point(
                        current.x + STEP_PIXELS * direction.getDx(),
                        current.y + STEP_PIXELS * direction.getDy()
                );
                if (distances.containsKey(next)) {
                    continue;
                }
                probe.setLocation(feet.x + (next.x - start.x), feet.y + (next.y - start.y));
                if (probe.x < 0 || probe.y < 0
                        || probe.getMaxX() > roomWidthPx || probe.getMaxY() > roomHeightPx
                        || room.checkCollision(probe)) {
                    continue;
                }
                distances.put(next, nextDistance);
                queue.add(next);
            }
        }
        return distances;
    }
}
