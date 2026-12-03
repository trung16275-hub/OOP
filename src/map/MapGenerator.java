package map;

import model.Enemy;
import model.boss.Boss1;
import model.boss.Boss4;
import model.boss.boss2.Boss2;
import model.creep.AttackCreep;
import model.creep.Deathmoth;
import model.creep.Duck;
import model.creep.Wretch;
import model.pickup.AmmoPickup;
import model.pickup.FloorKeyPickup;
import model.prop.RoomProp;
import screens.lighting.LightSource;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.Queue;

/**
 * Bộ tạo bản đồ ngẫu nhiên cho hầm ngục.
 * Tạo ra chuỗi phòng liên kết trên lưới 9x9, xác định phòng Boss, Shop và đặt cửa đối xứng.
 */
public class MapGenerator {
    private final Random rand;
    private final long seed;

    public MapGenerator() {
        this(System.currentTimeMillis());
    }

    public MapGenerator(long seed) {
        this.seed = seed;
        this.rand = new Random(seed);
    }

    public WorldMap generateFloor(int floorLevel) {
        return generateFloor(floorLevel, 7 + rand.nextInt(3)); // 7 - 9 phòng mỗi tầng
    }

    /**
     * Sinh toàn bộ tầng hầm ngục với số lượng phòng mục tiêu.
     */
    public WorldMap generateFloor(int floorLevel, int targetRooms) {
        if (floorLevel == 1) targetRooms = Math.max(5, targetRooms);
        WorldMap map = new WorldMap(floorLevel);
        int spawnX = 3;
        int spawnY = 3;

        // 1. Khởi tạo phòng SPAWN tại trung tâm (3, 3)
        Room spawnRoom = new Room(Room.RoomSize.SCREEN, Room.RoomType.SPAWN);
        map.addRoom(spawnX, spawnY, spawnRoom);

        List<Point> roomPositions = new ArrayList<>();
        roomPositions.add(new Point(spawnX, spawnY));

        // 2. Thuật toán rẽ nhánh ngẫu nhiên (Random Walk / Branching)
        Direction[] directions = Direction.values();
        while (roomPositions.size() < targetRooms) {
            Point current = roomPositions.get(rand.nextInt(roomPositions.size()));
            Direction dir = directions[rand.nextInt(directions.length)];

            int nx = current.x + dir.getDx();
            int ny = current.y + dir.getDy();

            // Giới hạn trong phạm vi an toàn của lưới
            if (nx >= 1 && nx <= WorldMap.GRID_SIZE - 2
                    && ny >= 1 && ny <= WorldMap.GRID_SIZE - 2
                    && !map.hasRoom(nx, ny)) {

                // Kiểm tra số lượng phòng kề cận để tránh các cụm phòng hình vuông dày đặc
                if (countAdjacentRooms(map, nx, ny) <= 2
                        && !createsSquareCluster(map, nx, ny)) {

                    int roll = rand.nextInt(10);
                    Room.RoomSize chosenSize;

                    if (roll < 2) {
                        chosenSize = Room.RoomSize.SMALL;
                    } else if (roll < 8) {
                        chosenSize = Room.RoomSize.SCREEN;
                    } else {
                        chosenSize = Room.RoomSize.BIG;
                    }

                    Room newRoom = new Room(chosenSize, Room.RoomType.NORMAL);
                    map.addRoom(nx, ny, newRoom);
                    roomPositions.add(new Point(nx, ny));
                }
            }
        }

        // Chọn 1 phòng bình thường xa spawn nhất làm boss room
        setBossRoom(map, spawnRoom);
        if (floorLevel == 1) {
            List<Room> normalRooms = map.getRooms().stream()
                    .filter(room -> room.getRoomType() == Room.RoomType.NORMAL).toList();
            // Leave the first combat room in place.
            Room slot = normalRooms.get(rand.nextInt(1, normalRooms.size()));
            Room puzzle = new Room(Room.RoomSize.BIG, Room.RoomType.PASSWORD_PUZZLE);
            puzzle.setCleared(true);
            map.addRoom(slot.getGridX(), slot.getGridY(), puzzle);
            List<Room> puppetSlots = normalRooms.subList(1, normalRooms.size()).stream()
                    .filter(room -> room != slot).toList();
            Room puppetSlot = puppetSlots.get(rand.nextInt(puppetSlots.size()));
            Room puppet = new Room(Room.RoomSize.BIG, Room.RoomType.PUPPET_PUZZLE);
            for (Direction dir : Direction.values()) {
                puppet.setDoorOffset(dir, dir.getDx() == 0 ? 24 : 14);
            }
            map.addRoom(puppetSlot.getGridX(), puppetSlot.getGridY(), puppet);
        }

        // Đục cửa đối xứng giữa các phòng kề nhau
        carveDoors(map);

        // Áp dụng layout phòng định sẵn
        applyRoomLayouts(map, floorLevel);

        // Sinh quái vật vào các phòng
        populateEnemies(map, floorLevel);
        if (floorLevel == 1) addFloorKey(map.getSpawnRoom(), map);

        // Thêm đèn
        populateLights(map);

        return map;
    }

    private void addFloorKey(Room room, WorldMap map) {
        // Keep the card on open carpet, with room for the player's feet around it.
        int centerX = room.getWidth() / 2;
        int startY = room.getPadY() + 6;
        for (int y = startY; y < room.getHeight() - room.getPadY() - 3; y++) {
            for (int offset = 0; offset < room.getWidth() / 2 - room.getPadX() - 3; offset++) {
                int x = centerX + offset;
                Rectangle clearance = new Rectangle(x * Room.TILE_SIZE - 8, y * Room.TILE_SIZE - 8, 48, 48);
                if (!room.checkCollision(clearance) && room.findNearestPickup(clearance) == null) {
                    room.getPickups().add(new FloorKeyPickup(x * Room.TILE_SIZE + 4, y * Room.TILE_SIZE + 8, map));
                    return;
                }
            }
        }
        throw new IllegalStateException("No space for Floor 1 keycard");
    }

    private int countAdjacentRooms(WorldMap map, int gx, int gy) {
        int count = 0;
        for (Direction dir : Direction.values()) {
            if (map.hasRoom(gx + dir.getDx(), gy + dir.getDy())) {
                count++;
            }
        }
        return count;
    }

    /**
     * Đục cửa kết nối giữa tất cả các phòng kề nhau trong lưới.
     */
    private void carveDoors(WorldMap map) {
        for (Room r : map.getRooms()) {
            for (Direction dir : Direction.values()) {
                int nx = r.getGridX() + dir.getDx();
                int ny = r.getGridY() + dir.getDy();

                if (map.hasRoom(nx, ny)) {
                    // Determine door position using the seed if not already set
                    if (r.getRoomType() != Room.RoomType.PUPPET_PUZZLE && !r.getDoors().containsKey(dir)) {
                        int offset;

                        if (dir == Direction.NORTH || dir == Direction.SOUTH) {
                            int minX = r.getPadX() + 3;
                            int maxX = r.getWidth() - r.getPadX() - 4;
                            offset = minX + rand.nextInt(Math.max(1, maxX - minX + 1));
                        } else {
                            int minY = r.getPadY() + 5;
                            int maxY = r.getHeight() - r.getPadY() - 4;
                            offset = minY + rand.nextInt(Math.max(1, maxY - minY + 1));
                        }

                        r.setDoorOffset(dir, offset);
                    }

                    boolean leadsToBoss = !map.isBossRoomUnlocked() && map.leadsToBoss(r, dir);

                    if (leadsToBoss) {
                        r.lockDoor(dir);
                        r.carveDoor(dir, false);
                    } else {
                        r.carveDoor(dir, r.isCleared());
                    }
                }
            }
        }
    }

    /**
     * Sinh kẻ thù và Boss vào các phòng.
     */

private void populateEnemies(WorldMap map, int floorLevel) {
    int creepSpawned = 0;

    for (Room r : map.getRooms()) {
        if (r.getRoomType() == Room.RoomType.BOSS) {
            Enemy boss = switch (floorLevel) {
                case 1 -> new Boss1();
                case 2 -> new Boss2();
                case 3 -> new Boss4();
                default -> throw new IllegalArgumentException(
                        "Unsupported floor: " + floorLevel
                );
            };

            Point bossSpawnPoint = r.getCenterSpawnPosition(
                    boss.getWidth(), boss.getHeight()
            );
            boss.setX(bossSpawnPoint.x);
            boss.setY(bossSpawnPoint.y);

            r.addEnemy(boss);
            r.setCleared(false);

        } else if (r.getRoomType() == Room.RoomType.NORMAL) {
            Enemy creep = null;

            if (floorLevel == 1 && creepSpawned == 0) {
                creep = new AttackCreep();
            } else if (floorLevel == 2) {
                if (creepSpawned == 0) {
                    creep = new Wretch();
                } else if (creepSpawned == 1) {
                    creep = new Deathmoth();
                }
            } else if (floorLevel == 3 && creepSpawned == 0) {
                creep = new AttackCreep();
            }

            if (creep != null) {
                Point spawnPoint = r.getCenterSpawnPosition(
                        creep.getWidth(), creep.getHeight()
                );

                creep.setX(spawnPoint.x);
                creep.setY(spawnPoint.y);

                r.addEnemy(creep);
                r.setCleared(false);
                creepSpawned++;
            } else {
                r.setCleared(true);
            }

        } else if (r.getRoomType() != Room.RoomType.PUPPET_PUZZLE) {
            r.setCleared(true);
        }
    }
}


    private void applyRoomLayouts(WorldMap map, int floorLevel) {
        FloorTheme theme = map.getTheme();
        AmmoPickup.Kind ammoKind = AmmoPickup.Kind.forFloor(floorLevel);

        for (Room r : map.getRooms()) {
            switch (theme) {
                case LEVEL_0_LOBBY -> RoomTemplate.applyFloor1Layout(r, rand, map);
                case LEVEL_2_PIPEDREAM -> RoomTemplate.applyFloor2Layout(r, rand, ammoKind, map);
                case LEVEL_3_OFFICE -> RoomTemplate.applyFloor3Layout(r, rand, ammoKind, map);
            }
        }
    }

    private void populateLights(WorldMap map) {
        FloorTheme theme = map.getTheme();
        for (Room r : map.getRooms()) {
            if (r.getPasswordPuzzle() != null) continue;
            int innerLeftPx = (r.getPadX() + 2) * Room.TILE_SIZE;
            int innerWidthPx = (r.getWidth() - (r.getPadX() + 2) * 2) * Room.TILE_SIZE;
            int wallY = (r.getPadY() + 2) * Room.TILE_SIZE;
            boolean isBoss = r.getRoomType() == Room.RoomType.BOSS;
            boolean nearBoss = map.isConnectedToBoss(r);

            int wallLightCount = (r.getWidth() - r.getPadX() * 2 <= 22) ? 1 : 2;
            if (r.getRoomSize() == Room.RoomSize.BIG) {
                wallLightCount = 3;
            }

            for (int i = 0; i < wallLightCount; i++) {
                double lightX = innerLeftPx + innerWidthPx * ((i + 1.0) / (wallLightCount + 1.0));
                int tileX = (int) lightX / Room.TILE_SIZE;
                int tileY = wallY / Room.TILE_SIZE;

                if (r.getTile(tileX, tileY) == TileType.FLOOR
                        || r.getTile(tileX - 1, tileY) == TileType.FLOOR
                        || r.getTile(tileX + 1, tileY) == TileType.FLOOR) {
                    continue;
                }

                if (theme == FloorTheme.LEVEL_2_PIPEDREAM) {
                    boolean emergencyRed = isBoss || (nearBoss && i == 0);
                    LightSource.Type lampType = emergencyRed
                            ? LightSource.Type.BULKHEAD_RED
                            : LightSource.Type.BULKHEAD_AMBER;
                    Color tint = emergencyRed
                            ? new Color(255, 85, 70)
                            : new Color(255, 190, 115);
                    boolean flickers = !emergencyRed && rand.nextInt(10) < 2;
                    r.addLight(new LightSource(
                            lampType, lightX, wallY, 175f, tint, 0.88f, flickers));
                } else {
                    boolean flickers = isBoss || (rand.nextInt(10) < (theme == FloorTheme.LEVEL_0_LOBBY ? 4 : 2));
                    r.addLight(new LightSource(
                            LightSource.Type.FLUORESCENT_TUBE,
                            lightX,
                            wallY,
                            170f,
                            theme.getLightTint(),
                            0.85f,
                            flickers
                    ));
                }
            }

            int innerTopPx = (r.getPadY() + 4) * Room.TILE_SIZE;
            int innerHeightPx = (r.getHeight() - (r.getPadY() + 4) - (r.getPadY() + 2)) * Room.TILE_SIZE;
            int innerWidthTiles = r.getWidth() - (r.getPadX() + 2) * 2;
            int innerHeightTiles = r.getHeight() - (r.getPadY() + 4) - (r.getPadY() + 2);

            int cols = innerWidthTiles >= 36 ? 3 : (innerWidthTiles >= 22 ? 2 : 1);
            int rows = innerHeightTiles >= 18 ? 2 : 1;
            float overheadRadius = innerWidthTiles >= 36 ? 195f : (innerWidthTiles >= 22 ? 170f : 155f);

            int maxLightCount = r.getRoomSize() == Room.RoomSize.BIG ? 5 : 3;
            int curLightCount = 0;
            Color poolTint = (theme == FloorTheme.LEVEL_2_PIPEDREAM && isBoss)
                    ? new Color(255, 130, 110)
                    : theme.getLightTint();

            for (int row = 0; row < rows; row++) {
                double yFrac = (rows == 1) ? 0.56 : (row == 0 ? 0.36 : 0.74);
                double poolY = innerTopPx + innerHeightPx * yFrac + rand.nextInt(-36, 37);

                for (int col = 0; col < cols; col++) {
                    if (curLightCount >= maxLightCount) continue;
                    if (curLightCount > 0 && rand.nextInt(6) < 2) continue;

                    double poolX = innerLeftPx + innerWidthPx * ((col + 1.0) / (cols + 1.0))
                            + rand.nextInt(-40, 41);

                    boolean flickers = (isBoss && rand.nextInt(10) < 4)
                            || (rand.nextInt(10) < 2);
                    float intensity = (rand.nextInt(4) > 0)
                            ? (theme == FloorTheme.LEVEL_2_PIPEDREAM ? 0.72f : 0.82f)
                            : 0.48f;

                    r.addLight(new LightSource(
                            LightSource.Type.OVERHEAD_PANEL,
                            poolX,
                            poolY,
                            overheadRadius,
                            poolTint,
                            intensity,
                            flickers
                    ));
                    curLightCount++;
                }
            }

            // Floor 3 accent point lights: lit/flickering vending machines & eerie void wall cracks
            if (theme == FloorTheme.LEVEL_3_OFFICE) {
                for (RoomProp prop : r.getProps()) {
                    if (prop.spriteKey().contains("vending_machine_on")
                            || prop.spriteKey().contains("vending_machine_flicker")) {
                        boolean flick = prop.spriteKey().contains("flicker");
                        r.addLight(new LightSource(
                                LightSource.Type.POINT,
                                prop.x() + prop.width() / 2.0,
                                prop.y() + prop.height() * 0.65,
                                95f,
                                new Color(255, 225, 160),
                                0.65f,
                                flick
                        ));
                    }
                }
                int northBotY = r.getPadY() + 3;
                for (int tx = r.getPadX() + 2; tx <= r.getWidth() - r.getPadX() - 3; tx++) {
                    String wallOv = r.getWallTileOverride(tx, northBotY);
                    if (wallOv != null && wallOv.contains("void_crack")) {
                        r.addLight(new LightSource(
                                LightSource.Type.POINT,
                                (tx + 0.5) * Room.TILE_SIZE,
                                (northBotY + 0.6) * Room.TILE_SIZE,
                                85f,
                                new Color(130, 235, 255),
                                0.55f,
                                true
                        ));
                    }
                }
            }
        }
    }

    public void setBossRoom(WorldMap map, Room spawnRoom) { // Now use BFS
        if (spawnRoom == null) return;

        Point start = new Point(spawnRoom.getGridX(), spawnRoom.getGridY());
        Queue<Point> queue = new LinkedList<>();
        Set<Point> visited = new HashSet<>();

        queue.offer(start);
        visited.add(start);

        Point furthestPoint = start;

        while (!queue.isEmpty()) {
            Point current = queue.poll();
            furthestPoint = current;

            for (Direction dir : Direction.values()) {
                int nextX = current.x + dir.getDx();
                int nextY = current.y + dir.getDy();
                Point neighbor = new Point(nextX, nextY);

                // Check if a room exists at (nextX, nextY) and hasn't been visited
                if (!visited.contains(neighbor) && map.getRoom(nextX, nextY) != null) {
                    visited.add(neighbor);
                    queue.offer(neighbor);
                }
            }
        }

        if (!furthestPoint.equals(start)) {
            Room foundRoom = map.getRoom(furthestPoint.x, furthestPoint.y);

            if (foundRoom != null && foundRoom.getRoomType() != Room.RoomType.SPAWN) {
                Room bossRoom = new Room(Room.RoomSize.BIG, Room.RoomType.BOSS);
                map.addRoom(furthestPoint.x, furthestPoint.y, bossRoom);
            }
        }
    }

    private boolean createsSquareCluster(WorldMap map, int x, int y) {
        // Check all 4 quadrants where (x, y) would be a corner of a 2x2 square
        int[][] offsets = {
                {-1, -1},
                {1, -1},
                {-1, 1},
                {1, 1}
        };

        for (int[] off : offsets) {
            int dx = off[0];
            int dy = off[1];

            if (map.hasRoom(x + dx, y)
                    && map.hasRoom(x, y + dy)
                    && map.hasRoom(x + dx, y + dy)) {
                return true;
            }
        }

        return false;
    }

    public long getSeed() {
        return seed;
    }
}
