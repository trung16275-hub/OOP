package map.layout;

import map.Direction;
import map.Room;
import map.RoomDecal;
import map.TileType;
import map.WorldMap;
import model.prop.RoomProp;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;
import java.util.Random;

/**
 * Shared pattern mapping, prop/decal validation, North-wall lamp slot math,
 * and boss-approach visual foreshadowing used across floor layout builders.
 */
public final class PropPlacementHelper {

    /** Callback invoked for each pattern token placed inside a room layout. */
    @FunctionalInterface
    public interface CellPlacer {
        void place(char token, int tx, int ty);
    }

    private PropPlacementHelper() {
    }

    /**
     * Maps an ASCII room template array onto the walkable safe interior (preserving 2-tile
     * doorway corridors and center spawn safety zones) and collects {@code 'P'} pickup anchors.
     */
    public static void applyPatternToRoom(Room room, String[] pattern, boolean allowMirror,
                                          Random rand, List<Point> pickupAnchors, CellPlacer placer) {
        boolean flipX = allowMirror && rand.nextBoolean();
        boolean flipY = allowMirror && rand.nextBoolean();

        int innerMinX = room.getPadX() + 4;
        int innerMaxX = room.getWidth() - room.getPadX() - 5;
        int innerMinY = room.getPadY() + 6;
        int innerMaxY = room.getHeight() - room.getPadY() - 5;

        int availW = Math.max(1, innerMaxX - innerMinX + 1);
        int availH = Math.max(1, innerMaxY - innerMinY + 1);
        int patH = pattern.length;
        int patW = pattern[0].length();
        int centerRadius = room.getRoomType() == Room.RoomType.BOSS ? 3 : 1;

        for (int py = 0; py < patH; py++) {
            int srcY = flipY ? (patH - 1 - py) : py;
            String row = pattern[srcY];
            for (int px = 0; px < patW; px++) {
                int srcX = flipX ? (patW - 1 - px) : px;
                char ch = row.charAt(srcX);
                if (ch == '.') {
                    continue;
                }

                int tx = innerMinX + (int) Math.round((px + 0.5) * availW / (double) patW - 0.5);
                int ty = innerMinY + (int) Math.round((py + 0.5) * availH / (double) patH - 0.5);
                tx = Math.max(innerMinX, Math.min(innerMaxX, tx));
                ty = Math.max(innerMinY, Math.min(innerMaxY, ty));

                if (room.isInDoorCorridor(tx, ty) || room.isCenterSafeZone(tx, ty, centerRadius)) {
                    continue;
                }

                if (ch == 'P') {
                    pickupAnchors.add(new Point(tx * Room.TILE_SIZE, ty * Room.TILE_SIZE));
                    continue;
                }

                placer.place(ch, tx, ty);
            }
        }
    }

    /** Paints subtle visual foreshadowing inside doorway corridors leading into the boss room. */
    public static void placeBossDoorForeshadow(Room room, WorldMap worldMap,
                                               String floorDecalA, String floorDecalB,
                                               String floorTileOverride) {
        int ts = Room.TILE_SIZE;
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int floorMinY = room.getPadY() + 4;
        int floorMaxY = room.getHeight() - room.getPadY() - 3;

        for (Direction dir : Direction.values()) {
            if (!room.hasDoor(dir) || !worldMap.leadsToBoss(room, dir)) {
                continue;
            }
            int offset = room.getDoorOffset(dir);
            int tx = switch (dir) {
                case NORTH, SOUTH -> offset;
                case WEST -> floorMinX;
                case EAST -> floorMaxX;
            };
            int ty = switch (dir) {
                case NORTH -> floorMinY;
                case SOUTH -> floorMaxY;
                case WEST, EAST -> offset;
            };

            if (floorTileOverride != null) {
                if (dir == Direction.NORTH || dir == Direction.SOUTH) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (room.getTile(tx + dx, ty) == TileType.FLOOR) {
                            room.setFloorTileOverride(tx + dx, ty, floorTileOverride);
                        }
                    }
                } else {
                    for (int dy = -1; dy <= 1; dy++) {
                        if (room.getTile(tx, ty + dy) == TileType.FLOOR) {
                            room.setFloorTileOverride(tx, ty + dy, floorTileOverride);
                        }
                    }
                }
            }
            if (floorDecalA != null && room.getTile(tx, ty) == TileType.FLOOR) {
                room.addFloorDecal(new RoomDecal(floorDecalA, tx * ts, ty * ts, ts, ts, 0, false, 0.90f));
            }
            if (floorDecalB != null) {
                int ax = Math.max(floorMinX, Math.min(floorMaxX, tx + (dir == Direction.EAST ? -1 : 1)));
                int ay = Math.max(floorMinY, Math.min(floorMaxY, ty + (dir == Direction.SOUTH ? -1 : 0)));
                if (room.getTile(ax, ay) == TileType.FLOOR) {
                    room.setFloorTileOverride(ax, ay, floorDecalB);
                }
            }
        }
    }

    /** Returns pixel X coordinates for evenly spaced North-wall lamp fixtures in {@code room}. */
    public static double[] getNorthWallLightPixelXs(Room room) {
        int innerLeftPx = (room.getPadX() + 2) * Room.TILE_SIZE;
        int innerWidthPx = (room.getWidth() - (room.getPadX() + 2) * 2) * Room.TILE_SIZE;
        int lightCount = room.getRoomSize() == Room.RoomSize.BIG
                ? 3 : ((room.getWidth() - room.getPadX() * 2 <= 22) ? 1 : 2);
        double[] xs = new double[lightCount];
        for (int i = 0; i < lightCount; i++) {
            xs[i] = innerLeftPx + innerWidthPx * ((i + 1.0) / (lightCount + 1.0));
        }
        return xs;
    }

    /** Converts a North-wall light world X coordinate into the canonical rounded tile column. */
    public static int toWallLightTileX(double lightWorldX) {
        return (int) Math.round(lightWorldX / Room.TILE_SIZE);
    }

    /** Reserves a 1-tile horizontal margin around North-wall lamp fixture slots. */
    public static boolean isNearWallLightSlot(Room room, int tx, int ty) {
        if (ty != room.getPadY() + 1 && ty != room.getPadY() + 2) {
            return false;
        }
        for (double lightX : getNorthWallLightPixelXs(room)) {
            int lightTx = toWallLightTileX(lightX);
            if (Math.abs(tx - lightTx) <= 1) {
                return true;
            }
        }
        return false;
    }

    /** Validates that a wall decal sits strictly on wall tiles, away from lamps, windows, and existing decals. */
    public static boolean canPlaceWallDecal(Room room, RoomDecal decal) {
        int ts = Room.TILE_SIZE;
        Rectangle bounds = new Rectangle(decal.x(), decal.y(), decal.width(), decal.height());
        int maxTileX = (bounds.x + bounds.width - 1) / ts;
        int maxTileY = (bounds.y + bounds.height - 1) / ts;
        for (int tx = bounds.x / ts; tx <= maxTileX; tx++) {
            for (int ty = bounds.y / ts; ty <= maxTileY; ty++) {
                if (room.getTile(tx, ty) != TileType.WALL || isNearWallLightSlot(room, tx, ty)) {
                    return false;
                }
                String override = room.getWallTileOverride(tx, ty);
                if (override != null && (override.contains("window")
                        || override.contains("fire_alarm")
                        || override.contains("void_crack"))) {
                    return false;
                }
            }
        }

        bounds.grow(4, 4);
        for (RoomDecal existing : room.getWallDecals()) {
            if (bounds.intersects(existing.x(), existing.y(), existing.width(), existing.height())) {
                return false;
            }
        }
        return true;
    }

    /** Checks whether a solid prop avoids walls, existing solid props, door corridors, and spawn centers. */
    public static boolean canPlaceSolidProp(Room room, RoomProp candidate) {
        if (candidate.y() < (room.getPadY() + 2) * Room.TILE_SIZE) {
            return false;
        }
        Rectangle bounds = candidate.getCollisionBounds();
        if (room.checkCollision(bounds)) {
            return false;
        }
        for (RoomProp existing : room.getProps()) {
            if (existing.solid() && bounds.intersects(existing.getCollisionBounds())) {
                return false;
            }
        }
        int minTx = Math.max(0, bounds.x / Room.TILE_SIZE);
        int maxTx = Math.min(room.getWidth() - 1, (bounds.x + bounds.width - 1) / Room.TILE_SIZE);
        int minTy = Math.max(0, bounds.y / Room.TILE_SIZE);
        int maxTy = Math.min(room.getHeight() - 1, (bounds.y + bounds.height - 1) / Room.TILE_SIZE);
        int centerRadius = room.getRoomType() == Room.RoomType.BOSS ? 3 : 1;
        for (int tx = minTx; tx <= maxTx; tx++) {
            for (int ty = minTy; ty <= maxTy; ty++) {
                if (room.isInDoorCorridor(tx, ty) || room.isCenterSafeZone(tx, ty, centerRadius)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Checks whether non-blocking floor dressing (e.g., chairs, PC towers) stays inside open floor bounds. */
    public static boolean isNonSolidPropClear(Room room, RoomProp candidate) {
        Rectangle bounds = candidate.getBounds();
        if (room.checkCollision(bounds)) {
            return false;
        }
        for (Direction dir : room.getDoors().keySet()) {
            if (room.isNearDoor(dir, bounds)) {
                return false;
            }
        }
        for (RoomProp existing : room.getProps()) {
            Rectangle existingBox = existing.solid() ? existing.getCollisionBounds() : existing.getBounds();
            if (bounds.intersects(existingBox)) {
                return false;
            }
        }
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int floorMinY = room.getPadY() + 4;
        int floorMaxY = room.getHeight() - room.getPadY() - 3;
        int minTx = Math.max(0, bounds.x / Room.TILE_SIZE);
        int maxTx = Math.min(room.getWidth() - 1, (bounds.x + bounds.width - 1) / Room.TILE_SIZE);
        int minTy = Math.max(0, bounds.y / Room.TILE_SIZE);
        int maxTy = Math.min(room.getHeight() - 1, (bounds.y + bounds.height - 1) / Room.TILE_SIZE);
        return minTx >= floorMinX && maxTx <= floorMaxX && minTy >= floorMinY && maxTy <= floorMaxY;
    }
}
