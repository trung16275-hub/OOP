package model.floor.darkness;

import map.Direction;
import map.Room;
import map.WorldMap;
import model.pickup.Pickup;
import model.pickup.key.Floor1KeyPickup;
import model.combatant.player.Player;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Relocates an uncollected Floor 1 key to a reachable spot in a nearby unlocked normal room
 * when a blackout begins.
 */
final class DarknessKeyRelocator {
    private static final int KEY_RELOCATION_RANGE = 2;

    private final Random random;

    DarknessKeyRelocator(Random random) {
        this.random = random;
    }

    void relocateIfPresent(WorldMap world, Room origin, Player player) {
        Floor1KeyPickup key = findFloorKey(origin);
        if (key == null || !key.canRelocate()) {
            return;
        }

        Map<Room, Set<Direction>> nearby = findNearbyRooms(world, origin);
        List<Room> destinations = new ArrayList<>(nearby.keySet());
        Collections.shuffle(destinations, random);

        for (Room target : destinations) {
            if (target.getRoomType() != Room.RoomType.NORMAL || findFloorKey(target) != null) {
                continue;
            }
            Point spot = findReachableKeySpot(target, nearby.get(target), player);
            if (spot == null) {
                continue;
            }

            // Move the key only after confirming a reachable destination room and tile.
            origin.getPickups().remove(key);
            target.getPickups().add(key);
            key.relocateTo(spot.x, spot.y);
            return;
        }
    }

    private static Floor1KeyPickup findFloorKey(Room room) {
        for (Pickup pickup : room.getPickups()) {
            if (pickup instanceof Floor1KeyPickup key) {
                return key;
            }
        }
        return null;
    }

    private static Map<Room, Set<Direction>> findNearbyRooms(WorldMap world, Room origin) {
        Map<Room, Set<Direction>> entrances = new HashMap<>();
        ArrayDeque<Room> queue = new ArrayDeque<>();
        queue.add(origin);

        // BFS by door depth, skipping boss rooms even as pass-through corridors.
        for (int depth = 0; depth < KEY_RELOCATION_RANGE && !queue.isEmpty(); depth++) {
            int roomsAtDepth = queue.size();
            for (int i = 0; i < roomsAtDepth; i++) {
                Room current = queue.remove();
                for (Direction direction : Direction.values()) {
                    Room next = world.getUnlockedNeighbor(current, direction);
                    if (next == null || next == origin || next.getRoomType() == Room.RoomType.BOSS) {
                        continue;
                    }
                    if (!entrances.containsKey(next)) {
                        entrances.put(next, new HashSet<>());
                        queue.add(next);
                    }
                    entrances.get(next).add(direction);
                }
            }
        }
        return entrances;
    }

    private Point findReachableKeySpot(Room room, Set<Direction> entrances, Player player) {
        List<Point> spots = room.findFloorPickupSpots();
        if (spots.isEmpty()) {
            return null;
        }

        Set<Point> reachableTiles = new HashSet<>();
        for (Direction direction : entrances) {
            Rectangle feet = RoomWalkability.getDoorMovementBounds(room, direction, player);
            for (Point point : RoomWalkability.findWalkablePoints(room, feet, Integer.MAX_VALUE).keySet()) {
                reachableTiles.add(toTile(point));
            }
        }
        spots.removeIf(spot -> !reachableTiles.contains(toTile(spot)));
        return spots.isEmpty() ? null : spots.get(random.nextInt(spots.size()));
    }

    private static Point toTile(Point point) {
        return new Point(point.x / Room.TILE_SIZE, point.y / Room.TILE_SIZE);
    }
}
