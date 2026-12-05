package map;

import model.Combatant;
import model.Enemy;
import model.pickup.Pickup;
import model.player.Player;
import model.prop.RoomProp;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Pure spatial, collision, overlap, drop-placement, and pickup-spot queries
 * operating over a {@link Room} without mutating candidate entity coordinates.
 */
public final class RoomPhysics {

    private RoomPhysics() {
    }

    /**
     * Checks whether {@code bounds} leaves room boundaries or overlaps solid tiles or solid props.
     */
    public static boolean checkCollision(Room room, Rectangle bounds) {
        if (room == null || bounds == null || bounds.width <= 0 || bounds.height <= 0) {
            return false;
        }
        int roomWidth = room.getWidth();
        int roomHeight = room.getHeight();
        if (bounds.x < 0 || bounds.y < 0
                || bounds.x + bounds.width > roomWidth * Room.TILE_SIZE
                || bounds.y + bounds.height > roomHeight * Room.TILE_SIZE) {
            return true;
        }

        int minTileX = Math.max(0, bounds.x / Room.TILE_SIZE);
        int maxTileX = Math.min(roomWidth - 1, (bounds.x + bounds.width - 1) / Room.TILE_SIZE);
        int minTileY = Math.max(0, bounds.y / Room.TILE_SIZE);
        int maxTileY = Math.min(roomHeight - 1, (bounds.y + bounds.height - 1) / Room.TILE_SIZE);

        for (int tx = minTileX; tx <= maxTileX; tx++) {
            int tileLeft = tx * Room.TILE_SIZE;
            int tileRight = tileLeft + Room.TILE_SIZE;
            for (int ty = minTileY; ty <= maxTileY; ty++) {
                if (room.isTileSolid(tx, ty)) {
                    int tileTop = ty * Room.TILE_SIZE;
                    int tileBottom = tileTop + Room.TILE_SIZE;
                    if (bounds.x < tileRight && bounds.x + bounds.width > tileLeft
                            && bounds.y < tileBottom && bounds.y + bounds.height > tileTop) {
                        return true;
                    }
                }
            }
        }

        for (RoomProp prop : room.getProps()) {
            if (prop.solid() && bounds.intersects(prop.getCollisionBounds())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether {@code bounds} overlaps any living combatant in {@code room} other than {@code mover}.
     */
    public static boolean checkCombatantCollision(Room room, Combatant mover, Rectangle bounds) {
        if (room == null || bounds == null) {
            return false;
        }
        if (mover != null && mover.ignoresCombatantCollision()) {
            return false;
        }
        Player player = room.getPlayer();
        if (player != null && player != mover && !player.isDead()
                && bounds.intersects(player.getMovementBounds())) {
            return true;
        }
        for (Enemy enemy : room.getEnemies()) {
            if (enemy != null && enemy != mover && !enemy.isDead()
                    && bounds.intersects(enemy.getMovementBounds())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Searches expanding diamond/square rings around {@code (preferredX, preferredY)} for a
     * non-colliding origin for {@code entity} without mutating {@code entity}'s stored coordinates.
     */
    public static Point findFreePosition(Room room, Combatant entity, double preferredX, double preferredY,
                                         List<? extends Combatant> reserved) {
        if (room == null || entity == null) {
            return null;
        }
        int roomWidthPx = room.getWidth() * Room.TILE_SIZE;
        int roomHeightPx = room.getHeight() * Room.TILE_SIZE;
        int maxRadius = Math.max(room.getWidth(), room.getHeight()) * Room.TILE_SIZE;

        for (int radius = 0; radius <= maxRadius; radius += 4) {
            for (int dy = -radius; dy <= radius; dy += 4) {
                for (int dx = -radius; dx <= radius;
                     dx += Math.abs(dy) == radius ? 4 : Math.max(4, 2 * radius)) {
                    if (radius != 0 && Math.abs(dx) != radius && Math.abs(dy) != radius) {
                        continue;
                    }
                    double candidateX = preferredX + dx;
                    double candidateY = preferredY + dy;
                    Rectangle bounds = entity.getMovementBounds(candidateX, candidateY);
                    if (bounds.x < 0 || bounds.y < 0
                            || bounds.getMaxX() > roomWidthPx || bounds.getMaxY() > roomHeightPx
                            || checkCollision(room, bounds)
                            || checkCombatantCollision(room, entity, bounds)) {
                        continue;
                    }
                    if (!intersectsAny(bounds, reserved)) {
                        return new Point((int) Math.round(candidateX), (int) Math.round(candidateY));
                    }
                }
            }
        }
        return null;
    }

    private static boolean intersectsAny(Rectangle bounds, List<? extends Combatant> reserved) {
        if (reserved == null) {
            return false;
        }
        for (Combatant other : reserved) {
            if (other != null && bounds.intersects(other.getMovementBounds())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Separates overlapping living enemies to nearby unobstructed coordinates.
     */
    public static void resolveCombatantOverlaps(Room room) {
        if (room == null) {
            return;
        }
        for (Enemy enemy : room.getEnemies()) {
            if (enemy == null || enemy.isDead()
                    || !checkCombatantCollision(room, enemy, enemy.getMovementBounds())) {
                continue;
            }
            Point position = findFreePosition(room, enemy, enemy.getX(), enemy.getY(), List.of());
            if (position != null) {
                enemy.setX(position.x);
                enemy.setY(position.y);
            }
        }
    }

    /**
     * Collects unobstructed pickup placement points across walkable interior floor tiles,
     * applying {@code (offsetX, offsetY)} pixel offsets from each tile's top-left corner.
     */
    public static List<Point> findFloorPickupSpots(Room room, int offsetX, int offsetY,
                                                   boolean allowFallback) {
        List<Point> spots = new ArrayList<>();
        if (room == null) {
            return spots;
        }
        int width = room.getWidth();
        int height = room.getHeight();
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                int px = x * Room.TILE_SIZE;
                int py = y * Room.TILE_SIZE;
                Rectangle clearance = new Rectangle(px - 8, py - 8, 48, 48);
                if (room.getTile(x, y) == TileType.FLOOR && !room.isInDoorCorridor(x, y)
                        && !checkCollision(room, clearance)
                        && findNearestPickupIndex(room, clearance) < 0) {
                    spots.add(new Point(px + offsetX, py + offsetY));
                }
            }
        }
        if (!spots.isEmpty() || !allowFallback) {
            return spots;
        }
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                int px = x * Room.TILE_SIZE;
                int py = y * Room.TILE_SIZE;
                Rectangle tileBox = new Rectangle(px + 2, py + 2, Room.TILE_SIZE - 4, Room.TILE_SIZE - 4);
                if (room.getTile(x, y) == TileType.FLOOR && !checkCollision(room, tileBox)
                        && findNearestPickupIndex(room, tileBox) < 0) {
                    spots.add(new Point(px + offsetX, py + offsetY));
                }
            }
        }
        return spots;
    }

    /** Picks a random valid floor pickup spot using standard {@code (4, 8)} sprite offsets. */
    public static Point choosePickupSpot(Room room, Random rand) {
        List<Point> spots = findFloorPickupSpots(room, 4, 8, true);
        if (spots.isEmpty()) {
            throw new IllegalStateException("Không đủ chỗ đặt vật phẩm");
        }
        return spots.get(rand.nextInt(spots.size()));
    }

    /** Finds a walkable, non-overlapping floor spot near the given center, optionally avoiding the center portal. */
    public static Point findDropPosition(Room room, double centerX, double centerY,
                                         int propW, int propH, boolean avoidPortal) {
        int dropX = (int) Math.round(centerX - propW / 2.0);
        int dropY = (int) Math.round(centerY - propH / 2.0);
        int midX = room.getWidth() / 2;
        int midY = room.getHeight() / 2;
        Rectangle portalReserve = new Rectangle(
                (midX - 1) * Room.TILE_SIZE - 8,
                (midY - 1) * Room.TILE_SIZE - 8,
                2 * Room.TILE_SIZE + 16,
                2 * Room.TILE_SIZE + 16
        );
        if (isValidDropPosition(room, dropX, dropY, propW, propH, avoidPortal, portalReserve)) {
            return new Point(dropX, dropY);
        }

        Point best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (int ty = 1; ty < room.getHeight() - 1; ty++) {
            for (int tx = 1; tx < room.getWidth() - 1; tx++) {
                if (room.getTile(tx, ty) != TileType.FLOOR) {
                    continue;
                }
                int cx = tx * Room.TILE_SIZE + Math.max(0, (Room.TILE_SIZE - propW) / 2);
                int cy = ty * Room.TILE_SIZE + Math.max(0, (Room.TILE_SIZE - propH) / 2);
                if (!isValidDropPosition(room, cx, cy, propW, propH, avoidPortal, portalReserve)) {
                    continue;
                }
                double distSq = Point.distanceSq(cx, cy, dropX, dropY);
                if (distSq < bestDistSq) {
                    bestDistSq = distSq;
                    best = new Point(cx, cy);
                }
            }
        }
        return best != null ? best : new Point(dropX, dropY);
    }

    private static boolean isValidDropPosition(Room room, int x, int y, int w, int h,
                                               boolean avoidPortal, Rectangle portalReserve) {
        if (x < 0 || y < 0
                || x + w > room.getWidth() * Room.TILE_SIZE
                || y + h > room.getHeight() * Room.TILE_SIZE) {
            return false;
        }
        Rectangle box = new Rectangle(x, y, w, h);
        if (checkCollision(room, box)) {
            return false;
        }
        if (avoidPortal && box.intersects(portalReserve)) {
            return false;
        }
        for (Pickup pickup : room.getPickups()) {
            if (pickup.prop().getBounds().intersects(box)) {
                return false;
            }
        }
        return true;
    }

    /** Returns the index of the nearest pickup within {@link Pickup#PICKUP_RANGE_PIXELS}, or {@code -1}. */
    public static int findNearestPickupIndex(Room room, Rectangle playerBounds) {
        if (room == null || playerBounds == null) {
            return -1;
        }
        List<Pickup> pickups = room.getPickups();
        int nearest = -1;
        double nearestDistance = Pickup.PICKUP_RANGE_PIXELS;
        for (int i = 0; i < pickups.size(); i++) {
            double distance = rectangleDistance(playerBounds, pickups.get(i).prop().getBounds());
            if (distance <= nearestDistance && (nearest == -1 || distance < nearestDistance)) {
                nearestDistance = distance;
                nearest = i;
            }
        }
        return nearest;
    }

    /**
     * Checks line-of-sight between two world coordinates against solid tiles and solid props
     * using 4px stepped probes (stopping shy of solid obstacles).
     */
    public static boolean hasLineOfSight(Room room, double x1, double y1, double x2, double y2) {
        if (room == null) {
            return true;
        }
        double dist = Math.hypot(x2 - x1, y2 - y1);
        int steps = Math.max(1, (int) Math.ceil(dist / 4.0));
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            double px = x1 + (x2 - x1) * t;
            double py = y1 + (y2 - y1) * t;
            if (checkCollision(room, new Rectangle((int) Math.round(px) - 2, (int) Math.round(py) - 2, 4, 4))) {
                return false;
            }
        }
        return true;
    }

    /** Computes Euclidean distance between two axis-aligned rectangles (0 when intersecting). */
    public static double rectangleDistance(Rectangle a, Rectangle b) {
        double dx = Math.max(0, Math.max(b.getMinX() - a.getMaxX(), a.getMinX() - b.getMaxX()));
        double dy = Math.max(0, Math.max(b.getMinY() - a.getMaxY(), a.getMinY() - b.getMaxY()));
        return Math.hypot(dx, dy);
    }
}
