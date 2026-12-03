package map;

import game.SteamHazard;
import model.Enemy;
import model.boss.Boss1;
import model.boss.Boss4;
import model.boss.boss2.Boss2;
import model.creep.AttackCreep;
import model.creep.Deathmoth;
import model.creep.Duck;
import model.creep.Wretch;
import model.pickup.AmmoPickup;
import model.pickup.AntidotePickup;
import model.pickup.Floor2KeyPickup;
import model.pickup.NotePickup;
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
        if (floorLevel == 2) targetRooms = Math.max(5, targetRooms);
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

        // Đục cửa đối xứng giữa các phòng kề nhau
        carveDoors(map);

        // Áp dụng layout phòng định sẵn
        applyRoomLayouts(map, floorLevel);

        // Sinh quái vật vào các phòng
        populateEnemies(map, floorLevel);

        // Thêm đèn
        populateLights(map);

        if (floorLevel == 2) {
            placeFloor2Pickups(map);
            placeSteamHazards(map);
        }
        return map;
    }

    private void placeFloor2Pickups(WorldMap map) {
        List<Room> rooms = new ArrayList<>();
        for (Room room : map.getRooms()) {
            if (room.getRoomType() == Room.RoomType.NORMAL) rooms.add(room);
        }
        Collections.shuffle(rooms, rand);
        for (int i = 0; i < map.getKeysRequired(); i++) {
            Room room = rooms.get(i);
            Point keySpot = chooseFloor2PickupSpot(room);
            room.getPickups().add(new Floor2KeyPickup(keySpot.x, keySpot.y, map));
            Point antidoteSpot = chooseFloor2PickupSpot(room);
            room.getPickups().add(new AntidotePickup(antidoteSpot.x, antidoteSpot.y));
        }

        List<String> notes = new ArrayList<>(List.of("pipedream_air", "pipedream_pipes",
                "pipedream_antidote", "pipedream_key", "pipedream_entities", "pipedream_three_keys",
                "pipedream_steam", "pipedream_steam_keys"));
        Collections.shuffle(notes, rand);
        rooms.add(map.getSpawnRoom());
        int placed = 0;
        // Mỗi lượt chỉ đặt một note trong mỗi phòng.
        for (int pass = 0; pass < 2; pass++) {
            Collections.shuffle(rooms, rand);
            for (Room room : rooms) {
                Point spot = chooseFloor2PickupSpot(room);
                room.getPickups().add(new NotePickup(spot.x, spot.y, notes.get(placed++), "Đọc mẩu giấy", true));
                if (placed == notes.size()) return;
            }
        }
    }

    private void placeSteamHazards(WorldMap map) {
        List<Room> candidates = new ArrayList<>();
        for (Room room : map.getRooms()) {
            if (room.getRoomType() == Room.RoomType.NORMAL) candidates.add(room);
        }
        Collections.shuffle(candidates, rand);
        int remaining = (int) Math.round(candidates.size() * 0.35);
        for (Room room : candidates) {
            if (remaining == 0) return;
            List<SteamHazard> spots = findSteamHazardSpots(room);
            if (spots.isEmpty()) continue;

            SteamHazard first = spots.get(rand.nextInt(spots.size()));
            room.getSteamHazards().add(first);
            remaining--;
            if (rand.nextBoolean()) {
                spots.removeIf(spot -> spot.getPlacementBounds().intersects(first.getPlacementBounds()));
                if (!spots.isEmpty()) room.getSteamHazards().add(spots.get(rand.nextInt(spots.size())));
            }
        }
    }

    private List<SteamHazard> findSteamHazardSpots(Room room) {
        List<SteamHazard> spots = new ArrayList<>();
        int westFloorX = room.getPadX() + 2;
        int eastFloorX = room.getWidth() - room.getPadX() - 3;
        int roomSpan = (eastFloorX - westFloorX + 1) * Room.TILE_SIZE;
        for (Direction wall : List.of(Direction.WEST, Direction.EAST)) {
            Direction direction = wall.opposite();
            int floorX = wall == Direction.WEST ? westFloorX : eastFloorX;
            int nozzleX = (floorX + (wall == Direction.EAST ? 1 : 0)) * Room.TILE_SIZE;
            for (int y = room.getPadY() + 5; y <= room.getHeight() - room.getPadY() - 4; y++) {
                if (room.hasDoor(wall) && Math.abs(y - room.getDoorOffset(wall)) <= 2) continue;
                if (room.hasDoor(direction) && Math.abs(y - room.getDoorOffset(direction)) <= 2) continue;
                if (room.getTile(floorX, y) != TileType.FLOOR
                        || room.getTile(floorX + wall.getDx(), y) != TileType.WALL) continue;

                // Thân ống nằm trên tường, kiểm tra va chạm ở phần hơi vươn vào sàn.
                SteamHazard hazard = new SteamHazard(nozzleX, y * Room.TILE_SIZE + Room.TILE_SIZE / 2,
                        direction, roomSpan, rand.nextDouble() * 8);
                if (!room.checkCollision(hazard.getMaxPlumeBounds()) && !overlapsPickup(room, hazard)) {
                    spots.add(hazard);
                }
            }
        }
        return spots;
    }

    private boolean overlapsPickup(Room room, SteamHazard hazard) {
        Rectangle bounds = hazard.getPlacementBounds();
        return room.getPickups().stream().anyMatch(pickup -> bounds.intersects(pickup.prop().getBounds()));
    }

    private Point chooseFloor2PickupSpot(Room room) {
        List<Point> spots = new ArrayList<>();
        for (int y = 1; y < room.getHeight() - 1; y++) {
            for (int x = 1; x < room.getWidth() - 1; x++) {
                if (room.getTile(x, y) != TileType.FLOOR || room.isInDoorCorridor(x, y)) continue;
                int px = x * Room.TILE_SIZE;
                int py = y * Room.TILE_SIZE;
                Rectangle clearance = new Rectangle(px - 8, py - 8, 48, 48);
                if (!room.checkCollision(clearance) && room.findNearestPickup(clearance) == null) {
                    spots.add(new Point(px + 4, py + 8));
                }
            }
        }
        if (spots.isEmpty()) throw new IllegalStateException("Không đủ chỗ đặt vật phẩm Floor 2");
        return spots.get(rand.nextInt(spots.size()));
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
                    if (!r.getDoors().containsKey(dir)) {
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

        } else {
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
