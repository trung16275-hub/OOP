package map;

import model.floor.darkness.DarknessController;
import model.floor.experiment.ExitTerminal;
import model.floor.experiment.ExperimentController;
import model.floor.experiment.SpecimenContainer;
import model.floor.pipedream.PipeDreamMechanic;
import model.floor.pipedream.SteamHazard;
import model.combatant.enemy.Enemy;
import model.combatant.enemy.boss.Boss1;
import model.combatant.enemy.boss.Boss4;
import model.combatant.enemy.boss.boss2.Boss2;
import model.combatant.enemy.creep.Clump;
import model.combatant.enemy.creep.Deathmoth;
import model.combatant.enemy.creep.ScaldHound;
import model.combatant.enemy.creep.Wretch;
import model.pickup.AmmoPickup;
import model.pickup.key.KeyPickup;
import model.pickup.FirearmPickup;
import model.pickup.key.Floor1KeyPickup;
import model.pickup.key.Floor2KeyPickup;
import model.pickup.key.Floor3KeyPickup;
import model.pickup.NotePickup;
import model.pickup.AntidotePickup;
import model.pickup.WeaponPickup;
import model.combatant.player.Player;
import model.prop.RoomProp;
import model.weapon.AlmondWater;
import model.weapon.firearm.Pistol;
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
    private static final List<String> EXPERIMENT_NOTE_IDS = List.of(
            "experiment_1", "experiment_2", "experiment_3", "experiment_4", "experiment_5");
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
        targetRooms = Math.max(map.getKeysRequired() + 2, targetRooms);
        if (map.getTheme() == FloorTheme.LEVEL_3_OFFICE) targetRooms = Math.max(targetRooms, map.getKeysRequired() + 3);
        int spawnX = 3;
        int spawnY = 3;

        // 1. Khởi tạo phòng SPAWN tại trung tâm (3, 3)
        Room spawnRoom = new Room(Room.RoomSize.SCREEN, Room.RoomType.SPAWN);
        map.addRoom(spawnX, spawnY, spawnRoom);

        Room exitRoom = map.getTheme() == FloorTheme.LEVEL_3_OFFICE ? reserveFloor3Exit(map, spawnRoom) : null;
        int branchTarget = exitRoom == null ? targetRooms : targetRooms - 2;

        List<Point> roomPositions = new ArrayList<>();
        roomPositions.add(new Point(spawnX, spawnY));

        // 2. Thuật toán rẽ nhánh ngẫu nhiên (Random Walk / Branching)
        Direction[] directions = Direction.values();
        List<Direction> explorationDoors = List.of(Direction.SOUTH, Direction.WEST, Direction.EAST);
        while (roomPositions.size() < branchTarget) {
            boolean placeSpawnNeighbor = exitRoom != null && roomPositions.size() <= explorationDoors.size();
            Point current = placeSpawnNeighbor ? roomPositions.getFirst()
                    : roomPositions.get(rand.nextInt(roomPositions.size()));
            Direction dir = placeSpawnNeighbor ? explorationDoors.get(roomPositions.size() - 1)
                    : directions[rand.nextInt(directions.length)];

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
        if (exitRoom == null) setBossRoom(map, spawnRoom);

        // Đục cửa đối xứng giữa các phòng kề nhau
        carveDoors(map, exitRoom);

        // Áp dụng layout phòng định sẵn
        applyRoomLayouts(map, floorLevel);

        // Sinh quái vật vào các phòng
        if (exitRoom != null) {
            placeFloor3Pickups(map);
            List<SpecimenContainer> specimens = RoomTemplate.applySpecimenRoomLayout(spawnRoom);
            ExitTerminal terminal = RoomTemplate.applyExitRoomLayout(exitRoom);
            map.setMechanic(new ExperimentController(map, spawnRoom, exitRoom, terminal,
                    specimens, new Random(rand.nextLong())));
        }

        populateEnemies(map, floorLevel);
        if (floorLevel == 1) {
            map.setMechanic(new DarknessController(new Random(rand.nextLong())));
            placeFloorKeys(map);
        }

        // Thêm đèn
        populateLights(map);
        if (floorLevel == 1) placeFloor1Notes(map);

        if (floorLevel == 2) {
            map.setMechanic(new PipeDreamMechanic());
            List<Room> normalRooms = placeBossKeys(map);
            placeFloor2Pickups(map, normalRooms);
            placeSteamHazards(map);
        }
        placeAlmondWater(map);
        return map;
    }

    private void placeAlmondWater(WorldMap map) {
        List<Room> candidates = new ArrayList<>();
        for (Room room : map.getRooms()) {
            if (room.getRoomType() == Room.RoomType.NORMAL) candidates.add(room);
        }
        Collections.shuffle(candidates, rand);
        for (Room room : candidates) {
            List<Point> spots = room.findFloorPickupSpots();
            if (spots.isEmpty()) continue;
            Point spot = spots.get(rand.nextInt(spots.size()));
            int uses = map.getTheme() == FloorTheme.LEVEL_0_LOBBY ? 3 : 1;
            room.getPickups().add(new WeaponPickup(spot.x, spot.y, AlmondWater.SPRITE_PATH,
                    new AlmondWater(uses)));
            return;
        }
    }

    private void placeFloorKeys(WorldMap map) {
        List<Room> candidates = new ArrayList<>();
        for (Room room : map.getRooms()) {
            if (room.getRoomType() == Room.RoomType.NORMAL) candidates.add(room);
        }
        Collections.shuffle(candidates, rand);
        int placed = 0;
        for (Room room : candidates) {
            List<Point> spots = room.findFloorPickupSpots();
            if (!spots.isEmpty()) {
                Point spot = spots.get(rand.nextInt(spots.size()));
                room.getPickups().add(new Floor1KeyPickup(spot.x, spot.y, map));
                if (placed == 0) {
                    Point pistolSpot = choosePickupSpot(room);
                    room.getPickups().add(new FirearmPickup(
                            new RoomProp("/pickups/weapons/pistol.png", pistolSpot.x, pistolSpot.y, 32, 32, false),
                            new Pistol(true)));
                }
                if (++placed == map.getKeysRequired()) return;
            }
        }
        throw new IllegalStateException("Không đủ chỗ đặt ba thẻ khóa Floor 1");
    }

    private void placeFloor1Notes(WorldMap map) {
        List<String> noteIds = new ArrayList<>(List.of("lobby_steady_light", "lobby_flashlight",
                "lobby_shifting_key", "lobby_key_warning", "lobby_landmarks", "lobby_three_keys"));
        Collections.shuffle(noteIds, rand);
        List<Room> candidates = new ArrayList<>();
        for (Room room : map.getRooms()) {
            if (room.getRoomType() == Room.RoomType.NORMAL || room.getRoomType() == Room.RoomType.SPAWN) {
                candidates.add(room);
            }
        }

        int placed = 0;
        // Mỗi lượt đặt tối đa một note trong mỗi phòng.
        for (int pass = 0; pass < 2; pass++) {
            Collections.shuffle(candidates, rand);
            for (Room room : candidates) {
                List<Point> spots = room.findFloorPickupSpots();
                if (spots.isEmpty()) continue;

                Point spot = spots.get(rand.nextInt(spots.size()));
                room.getPickups().add(new NotePickup(spot.x, spot.y, noteIds.get(placed), "Đọc mẩu giấy", true));
                if (++placed == noteIds.size()) return;
            }
        }
        throw new IllegalStateException("Không đủ chỗ đặt sáu note Floor 1");
    }

    private List<Room> placeBossKeys(WorldMap map) {
        List<Room> rooms = new ArrayList<>();
        for (Room room : map.getRooms()) {
            if (room.getRoomType() == Room.RoomType.NORMAL) rooms.add(room);
        }
        Collections.shuffle(rooms, rand);
        List<Room> keyRooms = rooms.subList(0, map.getKeysRequired());
        for (Room room : keyRooms) {
            Point keySpot = choosePickupSpot(room);
            room.getPickups().add(switch (map.getTheme()) {
                case LEVEL_0_LOBBY -> new Floor1KeyPickup(keySpot.x, keySpot.y, map);
                case LEVEL_2_PIPEDREAM -> new Floor2KeyPickup(keySpot.x, keySpot.y, map);
                case LEVEL_3_OFFICE -> new Floor3KeyPickup(keySpot.x, keySpot.y, map);
            });
        }
        return rooms;
    }

    private void placeFloor2Pickups(WorldMap map, List<Room> rooms) {
        for (int i = 0; i < map.getKeysRequired(); i++) {
            Room room = rooms.get(i);
            Point antidoteSpot = choosePickupSpot(room);
            room.getPickups().add(new AntidotePickup(antidoteSpot.x, antidoteSpot.y));
            if (room.getEnemies().isEmpty()) {
                spawnCreep(room, i % 2 == 0 ? new Wretch() : new Deathmoth());
                if (room.getRoomSize() == Room.RoomSize.BIG) {
                    spawnCreep(room, i % 2 == 0 ? new ScaldHound() : new Clump());
                }
            }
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
                Point spot = choosePickupSpot(room);
                room.getPickups().add(new NotePickup(spot.x, spot.y, notes.get(placed++), "Đọc mẩu giấy", true));
                if (placed == notes.size()) return;
            }
        }
    }

    private void placeSteamHazards(WorldMap map) {
        for (Room room : map.getRooms()) {
            boolean hasKey = room.getPickups().stream().anyMatch(KeyPickup.class::isInstance);
            Room.RoomSize size = room.getRoomSize();
            List<Rectangle> safeAreas = steamSafeAreas(room);
            if (size == Room.RoomSize.SMALL) {
                if (hasKey) {
                    placeOppositeSteamVents(room, Direction.NORTH, safeAreas, 1);
                    placeOppositeSteamVents(room, Direction.WEST, safeAreas, 1);
                } else {
                    Direction axis = rand.nextBoolean() ? Direction.NORTH : Direction.WEST;
                    placeOppositeSteamVents(room, axis, safeAreas, 1);
                }
            } else {
                int ventsPerWall = switch (size) {
                    case BIG -> hasKey ? 2 : 1;
                    default -> hasKey ? 2 : 1;
                };
                for (Direction wall : List.of(Direction.NORTH, Direction.WEST)) {
                    placeOppositeSteamVents(room, wall, safeAreas, ventsPerWall);
                }
            }
        }
    }

    private void placeOppositeSteamVents(Room room, Direction wall, List<Rectangle> safeAreas, int count) {
        List<SteamHazard> firstSpots = findSteamVentSpots(room, wall, safeAreas);
        List<SteamHazard> oppositeSpots = findSteamVentSpots(room, wall.opposite(), safeAreas);
        List<SteamHazard> firstVents = new ArrayList<>();
        List<SteamHazard> oppositeVents = new ArrayList<>();
        int minSpacing = room.getRoomSize() == Room.RoomSize.BIG ? 5 * Room.TILE_SIZE : 3 * Room.TILE_SIZE;

        // Facing vents can share a lane, leaving more room to wait between jets.
        for (SteamHazard spot : firstSpots) {
            if (firstVents.size() == count) break;
            if (distanceToNearestVent(spot, firstVents) < minSpacing) continue;
            for (SteamHazard opposite : oppositeSpots) {
                if (steamLane(spot) != steamLane(opposite)) continue;
                firstVents.add(spot);
                oppositeVents.add(opposite);
                break;
            }
        }

        fillSteamWall(room, firstSpots, firstVents, count, minSpacing);
        fillSteamWall(room, oppositeSpots, oppositeVents, count, minSpacing);
    }

    private void fillSteamWall(Room room, List<SteamHazard> spots, List<SteamHazard> vents,
                               int count, int minSpacing) {
        while (vents.size() < count) {
            SteamHazard next = spots.stream()
                    .filter(spot -> !vents.contains(spot))
                    .filter(spot -> vents.isEmpty() || distanceToNearestVent(spot, vents) >= minSpacing)
                    .max(Comparator.comparingInt(spot -> distanceToNearestVent(spot, vents)))
                    .orElse(null);
            if (next == null && minSpacing > 2 * Room.TILE_SIZE) {
                next = spots.stream()
                        .filter(spot -> !vents.contains(spot))
                        .filter(spot -> vents.isEmpty() || distanceToNearestVent(spot, vents) >= 2 * Room.TILE_SIZE)
                        .max(Comparator.comparingInt(spot -> distanceToNearestVent(spot, vents)))
                        .orElse(null);
            }
            if (next == null) {
                break;
            }
            vents.add(next);
        }
        room.getSteamHazards().addAll(vents);
    }

    private int distanceToNearestVent(SteamHazard spot, List<SteamHazard> vents) {
        return vents.stream().mapToInt(vent -> Math.abs(steamLane(spot) - steamLane(vent)))
                .min().orElse(Integer.MAX_VALUE);
    }

    private int steamLane(SteamHazard vent) {
        return vent.getDirection().getDx() == 0 ? vent.getNozzleX() : vent.getNozzleY();
    }

    private List<SteamHazard> findSteamVentSpots(Room room, Direction wall, List<Rectangle> safeAreas) {
        List<SteamHazard> spots = new ArrayList<>();
        int left = room.getPadX() + 2;
        int right = room.getWidth() - room.getPadX() - 3;
        int top = room.getPadY() + 4;
        int bottom = room.getHeight() - room.getPadY() - 3;
        int tile = Room.TILE_SIZE;

        boolean sideWall = wall.getDx() != 0;
        int first = sideWall ? top : left;
        int last = sideWall ? bottom : right;
        int spanTiles = sideWall ? right - left + 1 : bottom - top + 1;
        int lengthTiles = room.getRoomSize() == Room.RoomSize.BIG ? Math.min(spanTiles, 16) : spanTiles;
        int length = lengthTiles * tile;
        for (int offset = first; offset <= last; offset++) {
            int x = sideWall ? (wall == Direction.WEST ? left : right) : offset;
            int y = sideWall ? offset : (wall == Direction.NORTH ? top : bottom);
            if (room.getTile(x + wall.getDx(), y + wall.getDy()) != TileType.WALL) continue;

            int nozzleX = x * tile + (wall.getDx() + 1) * tile / 2;
            int nozzleY = y * tile + (wall.getDy() + 1) * tile / 2;
            SteamHazard hazard = new SteamHazard(nozzleX, nozzleY, wall.opposite(), length, rand.nextLong());
            Rectangle plume = hazard.getMaxPlumeBounds();
            if (safeAreas.stream().noneMatch(plume::intersects)) spots.add(hazard);
        }
        Collections.shuffle(spots, rand);
        return spots;
    }

    private List<Rectangle> steamSafeAreas(Room room) {
        List<Rectangle> areas = new ArrayList<>();
        Player player = new Player();
        for (Direction door : Direction.values()) {
            if (!room.hasDoor(door)) continue;
            Point spawn = room.getDoorSpawnPosition(door.opposite());
            player.setX(spawn.x);
            player.setY(spawn.y);
            Rectangle spawnBounds = player.getMovementBounds();
            spawnBounds.grow(2, 0); // The movement hitbox moves slightly when the player turns.
            areas.add(spawnBounds);
        }
        if (room.getRoomType() == Room.RoomType.SPAWN) {
            Point spawn = room.getCenterSpawnPosition(player.getWidth(), player.getHeight());
            player.setX(spawn.x);
            player.setY(spawn.y);
            Rectangle spawnBounds = player.getMovementBounds();
            spawnBounds.grow(2, 0); // The movement hitbox moves slightly when the player turns.
            areas.add(spawnBounds);
        }
        for (var pickup : room.getPickups()) {
            if (pickup instanceof KeyPickup) {
                Rectangle keyArea = pickup.prop().getBounds();
                keyArea.grow(Room.TILE_SIZE / 4, Room.TILE_SIZE / 4);
                areas.add(keyArea);
            }
        }
        return areas;
    }

    private Point choosePickupSpot(Room room) {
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
        if (spots.isEmpty()) {
            for (int y = 1; y < room.getHeight() - 1; y++) {
                for (int x = 1; x < room.getWidth() - 1; x++) {
                    if (room.getTile(x, y) != TileType.FLOOR) continue;
                    int px = x * Room.TILE_SIZE;
                    int py = y * Room.TILE_SIZE;
                    Rectangle box = new Rectangle(px, py, Room.TILE_SIZE, Room.TILE_SIZE);
                    if (!room.checkCollision(box) && room.findNearestPickup(box) == null) {
                        spots.add(new Point(px + 4, py + 8));
                    }
                }
            }
        }
        if (spots.isEmpty()) throw new IllegalStateException("Không đủ chỗ đặt vật phẩm");
        return spots.get(rand.nextInt(spots.size()));
    }

    private Room reserveFloor3Exit(WorldMap map, Room spawnRoom) {
        Direction direction = Direction.NORTH;
        int exitX = spawnRoom.getGridX() + direction.getDx();
        int exitY = spawnRoom.getGridY() + direction.getDy();
        Room exitRoom = new Room(Room.RoomSize.SCREEN, Room.RoomType.EXIT);
        // Chừa trước cặp phòng Exit–Boss để nhánh ngẫu nhiên không cần đi qua cửa khóa.
        exitRoom.setCleared(true);
        map.addRoom(exitX, exitY, exitRoom);
        map.addRoom(exitX + direction.getDx(), exitY + direction.getDy(),
                new Room(Room.RoomSize.SCREEN, Room.RoomType.BOSS));
        return exitRoom;
    }

    private void placeFloor3Pickups(WorldMap map) {
        List<Room> rooms = new ArrayList<>();
        for (Room room : map.getRooms()) {
            if (room.getRoomType() == Room.RoomType.NORMAL) rooms.add(room);
        }
        Collections.shuffle(rooms, rand);
        int placed = 0;
        for (Room room : rooms) {
            List<Point> spots = findFloor3PickupSpots(room);
            if (!spots.isEmpty()) {
                Point spot = spots.get(rand.nextInt(spots.size()));
                room.getPickups().add(new Floor3KeyPickup(spot.x, spot.y, map));
                if (++placed == map.getKeysRequired()) break;
            }
        }
        if (placed != map.getKeysRequired()) {
            throw new IllegalStateException("Không đủ chỗ đặt khóa an ninh tầng 3");
        }

        List<String> noteIds = new ArrayList<>(EXPERIMENT_NOTE_IDS);
        Collections.shuffle(noteIds, rand);
        Collections.shuffle(rooms, rand);
        int notesPlaced = 0;
        for (Room room : rooms) {
            List<Point> spots = findFloor3PickupSpots(room);
            if (!spots.isEmpty()) {
                Point spot = spots.get(rand.nextInt(spots.size()));
                room.getPickups().add(new NotePickup(spot.x, spot.y, noteIds.get(notesPlaced),
                        "Đọc ghi chú"));
                if (++notesPlaced == noteIds.size()) return;
            }
        }
        throw new IllegalStateException("Không đủ chỗ đặt ghi chú tầng 3");
    }

    private List<Point> findFloor3PickupSpots(Room room) {
        List<Point> spots = new ArrayList<>();
        for (int y = room.getPadY() + 4; y < room.getHeight() - room.getPadY() - 2; y++) {
            for (int x = room.getPadX() + 2; x < room.getWidth() - room.getPadX() - 2; x++) {
                if (room.getTile(x, y) != TileType.FLOOR || room.isInDoorCorridor(x, y)) continue;
                int px = x * Room.TILE_SIZE;
                int py = y * Room.TILE_SIZE;
                Rectangle clearance = new Rectangle(px - 8, py - 8, 48, 48);
                if (!room.checkCollision(clearance) && room.findNearestPickup(clearance) == null) {
                    spots.add(new Point(px + 4, py + 4));
                }
            }
        }
        return spots;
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
    private void carveDoors(WorldMap map, Room exitRoom) {
        for (Room r : map.getRooms()) {
            for (Direction dir : Direction.values()) {
                int nx = r.getGridX() + dir.getDx();
                int ny = r.getGridY() + dir.getDy();

                Room neighbor = map.getRoom(nx, ny);
                if (neighbor != null) {
                    if ((r == exitRoom && neighbor.getRoomType() == Room.RoomType.NORMAL)
                            || (neighbor == exitRoom && r.getRoomType() == Room.RoomType.NORMAL)) continue;
                    // Tầng 3 chỉ có cửa từ Exit vào Boss, kể cả khi phòng khác nằm kề Boss.
                    if (exitRoom != null
                            && ((r.getRoomType() == Room.RoomType.BOSS && neighbor != exitRoom)
                            || (neighbor.getRoomType() == Room.RoomType.BOSS && r != exitRoom))) continue;
                    // Determine door position using the seed if not already set
                    if (!r.getDoors().containsKey(dir)) {
                        int offset;

                        if ((r.getRoomType() == Room.RoomType.SPAWN && neighbor == exitRoom)
                                || (r == exitRoom && neighbor.getRoomType() == Room.RoomType.SPAWN)
                                || (exitRoom != null && r.getRoomType() == Room.RoomType.BOSS)) {
                            offset = r.getWidth() / 2;
                        } else if (dir == Direction.NORTH || dir == Direction.SOUTH) {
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
            if (floorLevel == 3) {
                // The entrance is on the south wall. Start Duller in the open north lane.
                bossSpawnPoint.y = (r.getPadY() + 6) * Room.TILE_SIZE + Room.TILE_SIZE / 4;
            }
            boss.setX(bossSpawnPoint.x);
            boss.setY(bossSpawnPoint.y);

            r.addEnemy(boss);
            r.setCleared(false);

        } else if (floorLevel == 2 && r.getRoomType() == Room.RoomType.NORMAL) {
            if (r.getRoomSize() == Room.RoomSize.BIG) {
                spawnCreep(r, createFloor2Creep(creepSpawned++));
                spawnCreep(r, createFloor2Creep(creepSpawned++));
            } else if (creepSpawned < 4) {
                spawnCreep(r, createFloor2Creep(creepSpawned++));
            } else {
                r.setCleared(true);
            }

        } else {
            r.setCleared(true);
        }
    }
}

    private Enemy createFloor2Creep(int index) {
        return switch (Math.floorMod(index, 4)) {
            case 0 -> new Wretch();
            case 1 -> new Deathmoth();
            case 2 -> new ScaldHound();
            default -> new Clump();
        };
    }

    private void spawnCreep(Room room, Enemy creep) {
        Point center = room.getCenterSpawnPosition(creep.getWidth(), creep.getHeight());
        double offsetX = room.getEnemies().isEmpty() ? 0 : (room.getEnemies().size() % 2 == 1 ? -72 : 72);
        Point spawnPoint = room.findFreePosition(creep, center.x + offsetX, center.y, room.getEnemies());
        if (spawnPoint == null) {
            spawnPoint = center;
        }
        creep.setX(spawnPoint.x);
        creep.setY(spawnPoint.y);
        room.addEnemy(creep);
        room.setCleared(false);
    }

    private void applyRoomLayouts(WorldMap map, int floorLevel) {
        FloorTheme theme = map.getTheme();
        AmmoPickup.Kind ammoKind = AmmoPickup.Kind.forFloor(floorLevel);

        for (Room r : map.getRooms()) {
            switch (theme) {
                case LEVEL_0_LOBBY -> RoomTemplate.applyFloor1Layout(r, rand, map);
                case LEVEL_2_PIPEDREAM -> RoomTemplate.applyFloor2Layout(r, rand, ammoKind, map);
                case LEVEL_3_OFFICE -> {
                    if (r.getRoomType() != Room.RoomType.SPAWN && r.getRoomType() != Room.RoomType.EXIT) {
                        RoomTemplate.applyFloor3Layout(r, rand, ammoKind, map);
                    }
                }
            }
        }
    }

    private void populateLights(WorldMap map) {
        FloorTheme theme = map.getTheme();
        for (Room r : map.getRooms()) {
            if (theme == FloorTheme.LEVEL_3_OFFICE
                    && (r.getRoomType() == Room.RoomType.SPAWN || r.getRoomType() == Room.RoomType.BOSS)) {
                continue;
            }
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
