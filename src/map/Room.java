package map;

import model.floor.pipedream.SteamHazard;
import model.Enemy;
import model.Combatant;
import model.prop.RoomProp;
import model.pickup.ContainerPickup;
import model.pickup.NotePickup;
import model.pickup.Pickup;
import model.player.Player;
import model.weapon.Weapon;
import screens.lighting.*;

import java.awt.*;
import java.util.*;
import java.util.List;

public class Room {

    public static final int TILE_SIZE = 32;
    public static final int DEFAULT_WIDTH = 32;
    public static final int DEFAULT_HEIGHT = 18;

    public enum RoomType {
        SPAWN,
        SHOP,
        BOSS,
        EXIT,
        NORMAL;
    }

    public enum RoomSize {
        SMALL(20, 14),
        SCREEN(32, 18),
        BIG(48, 28);

        public final int width;
        public final int height;

        RoomSize(int width, int height) {
            this.width = width;
            this.height = height;
        }
    }

    private RoomSize roomSize;
    private final int width;
    private final int height;
    private int gridX;
    private int gridY;
    private final int innerWidth;
    private final int innerHeight;
    private final int padX;
    private final int padY;

    private RoomType roomType;
    private final TileType[][] tiles;
    private final String[][] floorTileOverrides;
    private final String[][] wallTileOverrides;
    private List<RoomProp> props = new ArrayList<>();
    private final List<RoomDecal> floorDecals = new ArrayList<>();
    private final List<RoomDecal> wallDecals = new ArrayList<>();
    private final List<Point> pillarCenters = new ArrayList<>();


    private boolean cleared;
    private boolean visited;
    private boolean bossLocked;

    private final List<Enemy> enemies = new ArrayList<>();
    private Player player;
    private final List<Pickup> pickups = new ArrayList<>();
    private final List<SteamHazard> steamHazards = new ArrayList<>();
    private final Map<Direction, Boolean> doors = new EnumMap<>(Direction.class);
    private final Set<Direction> lockedDoors = EnumSet.noneOf(Direction.class);

    // Stores the tile coordinate: X coordinate for NORTH/SOUTH, Y coordinate for WEST/EAST
    private final Map<Direction, Integer> doorOffsets = new EnumMap<>(Direction.class);

    private final List<LightSource> lights = new ArrayList<>();

    // Constructor mặc định
    public Room() {
        this(RoomSize.SCREEN, RoomType.NORMAL);
    }

    public Room(RoomSize roomSize, RoomType type) {
        this.roomSize = roomSize;
        this.innerWidth = roomSize.width;
        this.innerHeight = roomSize.height;

        // Force the tile grid to be at least screen size (32x18)
        this.width = Math.max(innerWidth, RoomSize.SCREEN.width);
        this.height = Math.max(innerHeight, RoomSize.SCREEN.height);
        this.padX = (this.width - innerWidth) / 2;
        this.padY = (this.height - innerHeight) / 2;

        this.roomType = type;
        this.cleared = roomType == RoomType.SPAWN;
        this.bossLocked = roomType == RoomType.BOSS;

        this.tiles = new TileType[width][height];
        this.floorTileOverrides = new String[width][height];
        this.wallTileOverrides = new String[width][height];

        generateDefaultRoom();
    }

    public void generateDefaultRoom() {
        int floorMinX = padX + 2;
        int floorMaxX = width - padX - 3;
        int floorMinY = padY + 4;
        int floorMaxY = height - padY - 3;

        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                if (x >= floorMinX && x <= floorMaxX && y >= floorMinY && y <= floorMaxY) {
                    tiles[x][y] = TileType.FLOOR;
                } else {
                    tiles[x][y] = TileType.WALL;
                }
            }
        }
    }

    public void setDoorOffset(Direction dir, int offset) {
        doorOffsets.put(dir, offset);
    }

    public int getDoorOffset(Direction dir) {
        // Fallback to center if not set
        if (!doorOffsets.containsKey(dir)) {
            return (dir == Direction.NORTH || dir == Direction.SOUTH) ? width / 2 : height / 2;
        }
        return doorOffsets.get(dir);
    }

    public void carveDoor(Direction dir, boolean open) {
        TileType doorTile = open ? TileType.DOOR_OPEN : TileType.DOOR_CLOSED;
        doors.put(dir, open);
        int rawOffset = getDoorOffset(dir);
        int maxValid = (dir == Direction.NORTH || dir == Direction.SOUTH) ? width - 2 : height - 2;
        int offset = Math.max(1, Math.min(maxValid, rawOffset));

        switch (dir) {
            case NORTH -> {
                for (int x = offset - 1; x <= offset + 1; x++) {
                    tiles[x][0] = doorTile; // Door at top screen border
                    for (int y = 1; y <= padY + 3; y++) {
                        tiles[x][y] = TileType.FLOOR; // Hallway to inner room
                    }
                }
            }
            case SOUTH -> {
                for (int x = offset - 1; x <= offset + 1; x++) {
                    for (int y = height - padY - 2; y < height - 1; y++) {
                        tiles[x][y] = TileType.FLOOR; // Hallway to inner room
                    }
                    tiles[x][height - 1] = doorTile; // Door at bottom screen border
                }
            }
            case WEST -> {
                for (int y = offset - 1; y <= offset + 1; y++) {
                    tiles[0][y] = doorTile; // Door at left screen border
                    for (int x = 1; x <= padX + 1; x++) {
                        tiles[x][y] = TileType.FLOOR; // Hallway to inner room
                    }
                }
            }
            case EAST -> {
                for (int y = offset - 1; y <= offset + 1; y++) {
                    for (int x = width - padX - 2; x < width - 1; x++) {
                        tiles[x][y] = TileType.FLOOR; // Hallway to inner room
                    }
                    tiles[width - 1][y] = doorTile; // Door at right screen border
                }
            }
        }
    }

    public void openDoors() {
        for (Direction dir : doors.keySet()) {
            if (!lockedDoors.contains(dir)) {
                carveDoor(dir, true);
            }
        }
    }

    public void closeDoors() {
        for (Direction dir : doors.keySet()) {
            carveDoor(dir, false);
        }
    }



    public Direction checkDoorTrigger(double px, double py, int pw, int ph) {
        return checkDoorTrigger(new Rectangle((int) Math.round(px), (int) Math.round(py), pw, ph));
    }

    public boolean isNearDoor(Direction dir, Rectangle bounds) {
        int offset = (getDoorOffset(dir) - 1) * TILE_SIZE;
        int reach = 3 * TILE_SIZE;
        Rectangle area = switch (dir) {
            case NORTH -> new Rectangle(offset, 0, 3 * TILE_SIZE, reach);
            case SOUTH -> new Rectangle(offset, height * TILE_SIZE - reach, 3 * TILE_SIZE, reach);
            case WEST -> new Rectangle(0, offset, reach, 3 * TILE_SIZE);
            case EAST -> new Rectangle(width * TILE_SIZE - reach, offset, reach, 3 * TILE_SIZE);
        };
        return area.intersects(bounds);
    }

    public Direction checkDoorTrigger(Rectangle bounds) {
        int px = bounds.x;
        int py = bounds.y;
        int pw = bounds.width;
        int ph = bounds.height;

        // North Door
        if (doors.getOrDefault(Direction.NORTH, false)) {
            int doorPxX = getDoorOffset(Direction.NORTH) * TILE_SIZE;
            if (py <= 0.6 * TILE_SIZE && px + pw > doorPxX - TILE_SIZE && px < doorPxX + 2 * TILE_SIZE) {
                return Direction.NORTH;
            }
        }
        // South Door
        if (doors.getOrDefault(Direction.SOUTH, false)) {
            int doorPxX = getDoorOffset(Direction.SOUTH) * TILE_SIZE;
            if (py + ph >= (height - 0.6) * TILE_SIZE && px + pw > doorPxX - TILE_SIZE && px < doorPxX + 2 * TILE_SIZE) {
                return Direction.SOUTH;
            }
        }
        // West Door
        if (doors.getOrDefault(Direction.WEST, false)) {
            int doorPxY = getDoorOffset(Direction.WEST) * TILE_SIZE;
            if (px <= 0.6 * TILE_SIZE && py + ph > doorPxY - TILE_SIZE && py < doorPxY + 2 * TILE_SIZE) {
                return Direction.WEST;
            }
        }
        // East Door
        if (doors.getOrDefault(Direction.EAST, false)) {
            int doorPxY = getDoorOffset(Direction.EAST) * TILE_SIZE;
            if (px + pw >= (width - 0.6) * TILE_SIZE && py + ph > doorPxY - TILE_SIZE && py < doorPxY + 2 * TILE_SIZE) {
                return Direction.EAST;
            }
        }

        return null;
    }

    /**
     * Vị trí xuất hiện an toàn của Player khi bước từ phòng khác vào (ở cửa đối diện).
     */
    public Point getDoorSpawnPosition(Direction fromDir) {
        return switch (fromDir) {
            // Came from North -> spawn at South entrance inside hallway
            case NORTH -> {
                int southDoorX = getDoorOffset(Direction.SOUTH) * TILE_SIZE;
                yield new Point(southDoorX - 14, (height - 3) * TILE_SIZE - 12);
            }
            // Came from South -> spawn at North entrance inside hallway
            case SOUTH -> {
                int northDoorX = getDoorOffset(Direction.NORTH) * TILE_SIZE;
                yield new Point(northDoorX - 14, TILE_SIZE + 8);
            }
            // Came from West -> spawn at East entrance inside hallway
            case WEST -> {
                int eastDoorY = getDoorOffset(Direction.EAST) * TILE_SIZE;
                yield new Point((width - 3) * TILE_SIZE + 4, eastDoorY - 25);
            }
            // Came from East -> spawn at West entrance inside hallway
            case EAST -> {
                int westDoorY = getDoorOffset(Direction.WEST) * TILE_SIZE;
                yield new Point(TILE_SIZE + 4, westDoorY - 25);
            }

        };
    }
    public Point getCenterSpawnPosition(int entityWidth, int entityHeight) {
        int cx = (width * TILE_SIZE - entityWidth) / 2;
        int cy = ((padY + 4 + (height - padY - 3)) * TILE_SIZE / 2) - entityHeight / 2;
        return new Point(cx, cy);
    }

    public boolean isInDoorCorridor(int tx, int ty) {
        int floorMinX = padX + 2;
        int floorMaxX = width - padX - 3;
        int floorMinY = padY + 4;
        int floorMaxY = height - padY - 3;

        // Keep 2-tile walkable buffer around the entire inner room perimeter
        if (tx < floorMinX + 2 || tx > floorMaxX - 2 || ty < floorMinY + 2 || ty > floorMaxY - 2) {
            return true;
        }
        return false;
    }

    /** Returns true if tile (tx, ty) falls within {@code radiusTiles} of the room's floor center. */
    public boolean isCenterSafeZone(int tx, int ty, int radiusTiles) {
        int midX = width / 2;
        int midY = (padY + 4 + (height - padY - 3)) / 2;
        return Math.abs(tx - midX) <= radiusTiles && Math.abs(ty - midY) <= radiusTiles;
    }

    /** Sets an optional visual-only floor tile sprite path override at tile (x, y). */
    public void setFloorTileOverride(int x, int y, String spritePath) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            floorTileOverrides[x][y] = spritePath;
        }
    }

    /** Returns the visual-only floor tile sprite path override at tile (x, y), or null. */
    public String getFloorTileOverride(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            return null;
        }
        return floorTileOverrides[x][y];
    }

    /** Sets an optional visual-only wall tile sprite path override at tile (x, y). */
    public void setWallTileOverride(int x, int y, String spritePath) {
        if (x >= 0 && x < width && y >= 0 && y < height) {
            wallTileOverrides[x][y] = spritePath;
        }
    }

    /** Returns the visual-only wall tile sprite path override at tile (x, y), or null. */
    public String getWallTileOverride(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            return null;
        }
        return wallTileOverrides[x][y];
    }

    public void addWallDecal(RoomDecal decal) {
        if (decal != null) {
            wallDecals.add(decal);
        }
    }


    public void setPlayer(Player player) {
        this.player = player;
    }

    public boolean checkCombatantCollision(Combatant mover, Rectangle bounds) {
        if (player != null && player != mover && !player.isDead()
                && bounds.intersects(player.getMovementBounds())) {
            return true;
        }
        for (Enemy enemy : enemies) {
            if (enemy != null && enemy != mover && !enemy.isDead()
                    && bounds.intersects(enemy.getMovementBounds())) {
                return true;
            }
        }
        return false;
    }

    /** Finds nearby free space, also reserving positions of newly created enemies. */
    public Point findFreePosition(Combatant entity, double preferredX, double preferredY,
                                  List<? extends Combatant> reserved) {
        double oldX = entity.getX();
        double oldY = entity.getY();
        try {
            for (int radius = 0; radius <= Math.max(width, height) * TILE_SIZE; radius += 4) {
                for (int dy = -radius; dy <= radius; dy += 4) {
                    for (int dx = -radius; dx <= radius;
                            dx += Math.abs(dy) == radius ? 4 : Math.max(4, 2 * radius)) {
                        if (radius != 0 && Math.abs(dx) != radius && Math.abs(dy) != radius) continue;
                        entity.setX(preferredX + dx);
                        entity.setY(preferredY + dy);
                        Rectangle bounds = entity.getMovementBounds();
                        if (bounds.x < 0 || bounds.y < 0 || bounds.getMaxX() > width * TILE_SIZE
                                || bounds.getMaxY() > height * TILE_SIZE || checkCollision(bounds)
                                || checkCombatantCollision(entity, bounds)) continue;
                        boolean occupied = false;
                        for (Combatant other : reserved) {
                            if (bounds.intersects(other.getMovementBounds())) {
                                occupied = true;
                                break;
                            }
                        }
                        if (!occupied) return new Point((int) Math.round(entity.getX()), (int) Math.round(entity.getY()));
                    }
                }
            }
            return null;
        } finally {
            entity.setX(oldX);
            entity.setY(oldY);
        }
    }

    public void resolveCombatantOverlaps() {
        for (Enemy enemy : enemies) {
            if (enemy == null || enemy.isDead() || !checkCombatantCollision(enemy, enemy.getMovementBounds())) continue;
            Point position = findFreePosition(enemy, enemy.getX(), enemy.getY(), List.of());
            if (position != null) {
                enemy.setX(position.x);
                enemy.setY(position.y);
            }
        }
    }

    public boolean checkCollision(Rectangle bounds) {
        if (bounds == null || bounds.width <= 0 || bounds.height <= 0) {
            return false;
        }
        if (bounds.x < 0 || bounds.y < 0
                || bounds.x + bounds.width > width * TILE_SIZE
                || bounds.y + bounds.height > height * TILE_SIZE) {
            return true;
        }

        int minTileX = Math.max(0, bounds.x / TILE_SIZE);
        int maxTileX = Math.min(width - 1, (bounds.x + bounds.width - 1) / TILE_SIZE);
        int minTileY = Math.max(0, bounds.y / TILE_SIZE);
        int maxTileY = Math.min(height - 1, (bounds.y + bounds.height - 1) / TILE_SIZE);

        for (int tx = minTileX; tx <= maxTileX; tx++) {
            int tileLeft = tx * TILE_SIZE;
            int tileRight = tileLeft + TILE_SIZE;
            for (int ty = minTileY; ty <= maxTileY; ty++) {
                if (isTileSolid(tx, ty)) {
                    int tileTop = ty * TILE_SIZE;
                    int tileBottom = tileTop + TILE_SIZE;
                    if (bounds.x < tileRight && bounds.x + bounds.width > tileLeft
                            && bounds.y < tileBottom && bounds.y + bounds.height > tileTop) {
                        return true;
                    }
                }
            }
        }

        for (RoomProp prop : props) {
            if (prop.solid() && bounds.intersects(prop.getCollisionBounds())) {
                return true;
            }
        }
        return false;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getGridX() {
        return gridX;
    }

    public void setGridX(int gridX) {
        this.gridX = gridX;
    }

    public int getGridY() {
        return gridY;
    }

    public void setGridY(int gridY) {
        this.gridY = gridY;
    }

    public int getPadX() {
        return padX;
    }

    public int getPadY() {
        return padY;
    }

    public boolean isVisited() {
        return visited;
    }

    public void setVisited(boolean visited) {
        this.visited = visited;
    }

    public RoomType getRoomType() {
        return roomType;
    }

    public void setRoomType(RoomType roomType) {
        this.roomType = roomType;
    }

    public Map<Direction, Boolean> getDoors() {
        return doors;
    }

    public boolean hasDoor(Direction dir) {
        return doors.containsKey(dir);
    }

    boolean isDoorLocked(Direction dir) {
        return lockedDoors.contains(dir);
    }

    public List<Enemy> getEnemies() {
        return enemies;
    }

    public void addEnemy(Enemy enemy) {
        enemies.add(enemy);
    }

    void addPillarCenter(int x, int y) {
        pillarCenters.add(new Point(x, y));
    }

    public List<Point> getPillarCenters() {
        return List.copyOf(pillarCenters);
    }

    public List<RoomProp> getProps() {
        return props;
    }

    public void addProp(RoomProp prop) {
        props.add(prop);
    }

    /** Swaps an existing prop instance in place, returning false if it is absent. */
    public boolean replaceProp(RoomProp current, RoomProp replacement) {
        if (current == null || replacement == null) {
            return false;
        }
        int index = props.indexOf(current);
        if (index < 0) {
            return false;
        }
        props.set(index, replacement);
        return true;
    }

    public RoomSize getRoomSize() {
        return roomSize;
    }

    public void addFloorDecal(RoomDecal decal) {
        if (decal != null) {
            floorDecals.add(decal);
        }
    }

    public List<RoomDecal> getWallDecals() {
        return wallDecals;
    }

    public List<RoomDecal> getFloorDecals() {
        return floorDecals;
    }


    public List<Pickup> getPickups() {
        return pickups;
    }

    public List<SteamHazard> getSteamHazards() {
        return steamHazards;
    }

    public List<Point> findFloorPickupSpots() {
        List<Point> spots = new ArrayList<>();
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                int px = x * TILE_SIZE;
                int py = y * TILE_SIZE;
                Rectangle clearance = new Rectangle(px - 8, py - 8, 48, 48);
                if (getTile(x, y) == TileType.FLOOR && !isInDoorCorridor(x, y)
                        && !checkCollision(clearance) && findNearestPickup(clearance) == null) {
                    spots.add(new Point(px + 4, py + 8));
                }
            }
        }
        if (!spots.isEmpty()) {
            return spots;
        }
        // Fallback for dense/small rooms: accept any unobstructed floor tile clear of existing pickups.
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                int px = x * TILE_SIZE;
                int py = y * TILE_SIZE;
                Rectangle tileBox = new Rectangle(px + 2, py + 2, TILE_SIZE - 4, TILE_SIZE - 4);
                if (getTile(x, y) == TileType.FLOOR && !checkCollision(tileBox)
                        && findNearestPickup(tileBox) == null) {
                    spots.add(new Point(px + 4, py + 8));
                }
            }
        }
        return spots;
    }

    /** Finds a walkable, non-overlapping floor spot near the given world center, optionally avoiding the center portal. */
    public Point findDropPosition(double centerX, double centerY, int propW, int propH, boolean avoidPortal) {
        int dropX = (int) Math.round(centerX - propW / 2.0);
        int dropY = (int) Math.round(centerY - propH / 2.0);
        int midX = width / 2;
        int midY = height / 2;
        Rectangle portalReserve = new Rectangle(
                (midX - 1) * TILE_SIZE - 8,
                (midY - 1) * TILE_SIZE - 8,
                2 * TILE_SIZE + 16,
                2 * TILE_SIZE + 16
        );
        if (isValidDropPosition(dropX, dropY, propW, propH, avoidPortal, portalReserve)) {
            return new Point(dropX, dropY);
        }

        Point best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (int ty = 1; ty < height - 1; ty++) {
            for (int tx = 1; tx < width - 1; tx++) {
                if (getTile(tx, ty) != TileType.FLOOR) continue;
                int cx = tx * TILE_SIZE + Math.max(0, (TILE_SIZE - propW) / 2);
                int cy = ty * TILE_SIZE + Math.max(0, (TILE_SIZE - propH) / 2);
                if (!isValidDropPosition(cx, cy, propW, propH, avoidPortal, portalReserve)) continue;
                double distSq = Point.distanceSq(cx, cy, dropX, dropY);
                if (distSq < bestDistSq) {
                    bestDistSq = distSq;
                    best = new Point(cx, cy);
                }
            }
        }
        return best != null ? best : new Point(dropX, dropY);
    }

    private boolean isValidDropPosition(int x, int y, int w, int h,
                                        boolean avoidPortal, Rectangle portalReserve) {
        if (x < 0 || y < 0 || x + w > width * TILE_SIZE || y + h > height * TILE_SIZE) {
            return false;
        }
        Rectangle box = new Rectangle(x, y, w, h);
        if (checkCollision(box)) {
            return false;
        }
        if (avoidPortal && box.intersects(portalReserve)) {
            return false;
        }
        for (Pickup pickup : pickups) {
            if (pickup.prop().getBounds().intersects(box)) {
                return false;
            }
        }
        return true;
    }

    public Pickup findNearestPickup(Rectangle playerBounds) {
        int index = findNearestPickupIndex(playerBounds);
        return index < 0 ? null : pickups.get(index);
    }

    /** Returns the collected item or a note to read in place. */
    public Pickup collectNearestPickup(Player player, List<Weapon> weapons) {
        int index = findNearestPickupIndex(player.getMovementBounds());
        if (index < 0) {
            return null;
        }
        Pickup pickup = pickups.get(index);
        Pickup remaining = pickup.collect(player, weapons);
        if (remaining == pickup) {
            // Đọc note tại chỗ, kể cả note trong đồ đạc.
            if (pickup instanceof NotePickup) return pickup;
            if (pickup instanceof ContainerPickup container && container.contents() instanceof NotePickup note) {
                if (!container.prop().spriteKey().equals(container.openSpritePath())) {
                    RoomProp opened = container.openedProp();
                    replaceProp(container.prop(), opened);
                    pickups.set(index, new ContainerPickup(opened, container.openSpritePath(), container.contents()));
                }
                return note;
            }
            return null;
        }
        player.startPickupAnimation();
        if (remaining == null) {
            pickups.remove(index);
            if (pickup instanceof ContainerPickup container) {
                replaceProp(container.prop(), container.openedProp());
                return container.contents();
            }
            return pickup;
        }
        pickups.set(index, remaining);
        return null;
    }

    private int findNearestPickupIndex(Rectangle playerBounds) {
        int nearest = -1;
        double nearestDistance = Pickup.PICKUP_RANGE_PIXELS;
        for (int i = 0; i < pickups.size(); i++) {
            double distance = pickupDistance(playerBounds, pickups.get(i).prop().getBounds());
            if (distance <= nearestDistance && (nearest == -1 || distance < nearestDistance)) {
                nearestDistance = distance;
                nearest = i;
            }
        }
        return nearest;
    }

    public String findNearbyEnemyNote(Rectangle playerBounds) {
        String noteId = null;
        double nearestDistance = 2 * TILE_SIZE;
        for (RoomDecal decal : wallDecals) {
            if (decal.noteId() == null) {
                continue;
            }
            Rectangle bounds = new Rectangle(decal.x(), decal.y(), decal.width(), decal.height());
            double distance = pickupDistance(playerBounds, bounds);
            if (distance <= nearestDistance) {
                nearestDistance = distance;
                noteId = decal.noteId();
            }
        }
        return noteId;
    }

    private double pickupDistance(Rectangle playerBounds, Rectangle bounds) {
        double dx = Math.max(0, Math.max(bounds.getMinX() - playerBounds.getMaxX(),
                playerBounds.getMinX() - bounds.getMaxX()));
        double dy = Math.max(0, Math.max(bounds.getMinY() - playerBounds.getMaxY(),
                playerBounds.getMinY() - bounds.getMaxY()));
        return Math.hypot(dx, dy);
    }

    public List<LightSource> getLights() { return lights; }
    public void addLight(LightSource light) { lights.add(light); }

    public TileType getTile(int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) return TileType.WALL;
        return tiles[x][y];
    }

    public void setTile(int x, int y, TileType tile) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            throw new IndexOutOfBoundsException(
                    String.format("Tile coordinates (%d, %d) out of bounds for grid size (%d, %d)", x, y, width, height));
        }
        ;
        tiles[x][y] = tile;
    }

    public boolean isTileSolid (int x, int y) {
        if (x < 0 || x >= width || y < 0 || y >= height) {
            return true;
        }
        return tiles[x][y].isSolid();
    }

    public boolean isCleared () {
        return cleared;
    }

    public void setCleared(boolean cleared) {
        this.cleared = cleared;
    }

    public void spawnPortal() {
        int midX = width / 2;
        int midY = height / 2;
        tiles[midX][midY] = TileType.PORTAL;
        tiles[midX][midY - 1] = TileType.PORTAL;
        tiles[midX - 1][midY] = TileType.PORTAL;
        tiles[midX - 1][midY - 1] = TileType.PORTAL;
    }

    public void lockDoor(Direction dir) {
        lockedDoors.add(dir);
        if (doors.containsKey(dir)) {
            carveDoor(dir, false);
        }
    }

    public void unlockDoor(Direction dir) {
        lockedDoors.remove(dir);
    }

}
