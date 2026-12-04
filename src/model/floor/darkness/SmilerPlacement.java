package model.floor.darkness;

import map.Room;
import map.TileType;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Selects well-spaced positions for Smiler apparitions outside the blackout safe zone.
 */
final class SmilerPlacement {
    private static final int MAX_SMILERS = 36;
    private static final int SMILER_SPACING = 52;
    private static final int SMILER_SPACING_SQ = SMILER_SPACING * SMILER_SPACING;
    private static final int MIN_DISTANCE_OUTSIDE_ZONE = 30;
    private static final int NEAR_LIGHT_BAND = 145;
    private static final int CLEARANCE_HALF_WIDTH = 23;
    private static final int CLEARANCE_HALF_HEIGHT = 15;
    private static final int TILE_CENTER_OFFSET = Room.TILE_SIZE / 2;

    private SmilerPlacement() {
    }

    static List<Point> choosePositions(Room room, SafeZone zone, Random random) {
        if (zone == null) {
            return List.of();
        }

        List<Point> nearLight = new ArrayList<>();
        List<Point> corners = new ArrayList<>();
        List<Point> openFloor = new ArrayList<>();
        Rectangle clearance = new Rectangle(0, 0, CLEARANCE_HALF_WIDTH * 2, CLEARANCE_HALF_HEIGHT * 2);

        for (int y = 1; y < room.getHeight() - 1; y++) {
            for (int x = 1; x < room.getWidth() - 1; x++) {
                if (room.getTile(x, y) != TileType.FLOOR || room.isInDoorCorridor(x, y)) {
                    continue;
                }
                Point point = new Point(x * Room.TILE_SIZE + TILE_CENTER_OFFSET,
                        y * Room.TILE_SIZE + TILE_CENTER_OFFSET);
                double distance = point.distance(zone.getX(), zone.getY());
                clearance.setLocation(point.x - CLEARANCE_HALF_WIDTH, point.y - CLEARANCE_HALF_HEIGHT);
                if (distance < zone.getRadius() + MIN_DISTANCE_OUTSIDE_ZONE || room.checkCollision(clearance)) {
                    continue;
                }
                if (distance <= zone.getRadius() + NEAR_LIGHT_BAND) {
                    nearLight.add(point);
                } else if (isAdjacentToSolid(room, x, y)) {
                    corners.add(point);
                } else {
                    openFloor.add(point);
                }
            }
        }

        Collections.shuffle(nearLight, random);
        Collections.shuffle(corners, random);
        Collections.shuffle(openFloor, random);

        // Prioritize positions around the rim of the safe zone so apparitions are visible from shelter.
        List<Point> prioritized = new ArrayList<>(nearLight.size() + corners.size() + openFloor.size());
        prioritized.addAll(nearLight);
        prioritized.addAll(corners);
        prioritized.addAll(openFloor);

        List<Point> chosen = new ArrayList<>();
        for (Point candidate : prioritized) {
            if (isWellSpaced(candidate, chosen)) {
                chosen.add(candidate);
                if (chosen.size() == MAX_SMILERS) {
                    break;
                }
            }
        }
        return List.copyOf(chosen);
    }

    private static boolean isAdjacentToSolid(Room room, int x, int y) {
        return room.isTileSolid(x - 1, y)
                || room.isTileSolid(x + 1, y)
                || room.isTileSolid(x, y - 1)
                || room.isTileSolid(x, y + 1);
    }

    private static boolean isWellSpaced(Point candidate, List<Point> chosen) {
        for (Point existing : chosen) {
            if (candidate.distanceSq(existing) < SMILER_SPACING_SQ) {
                return false;
            }
        }
        return true;
    }
}
