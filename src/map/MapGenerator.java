package map;

import model.floor.darkness.DarknessController;
import model.floor.experiment.ExitTerminal;
import model.floor.experiment.ExperimentController;
import model.floor.experiment.SpecimenContainer;
import model.floor.pipedream.PipeDreamMechanic;
import model.floor.pipedream.SteamHazard;
import model.Enemy;
import model.boss.Boss1;
import model.boss.Boss4;
import model.boss.boss2.Boss2;
import model.creep.AttackCreep;
import model.creep.Clump;
import model.creep.Creep;
import model.creep.Deathmoth;
import model.creep.Duck;
import model.creep.Faceling;
import model.creep.Howler;
import model.creep.ScaldHound;
import model.creep.Stalker;
import model.creep.Wretch;
import model.pickup.AmmoPickup;
import model.pickup.BandagePickup;
import model.pickup.KevlarArmorPickup;
import model.pickup.key.KeyPickup;
import model.pickup.FirearmPickup;
import model.pickup.LiquidPain;
import model.pickup.key.Floor1KeyPickup;
import model.pickup.key.Floor2KeyPickup;
import model.pickup.key.Floor3KeyPickup;
import model.pickup.NotePickup;
import model.pickup.AntidotePickup;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.firearm.Pistol;
import map.layout.Floor1LayoutBuilder;
import map.layout.Floor2LayoutBuilder;
import map.layout.Floor3LayoutBuilder;
import map.layout.PropPlacementHelper;
import model.lighting.LightSource;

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

    private static final int MAX_GENERATION_ATTEMPTS = 32;
    private static final int MAX_WALK_ITERATIONS = 4000;

    /**
     * Sinh toàn bộ tầng hầm ngục với số lượng phòng mục tiêu.
     */
    public WorldMap generateFloor(int floorLevel, int targetRooms) {
        long baseSeed = rand.nextLong();
        IllegalStateException lastFailure = null;
        for (int attempt = 0; attempt < MAX_GENERATION_ATTEMPTS; attempt++) {
            rand.setSeed(baseSeed + attempt * 0x9E3779B97F4A7C15L);
            try {
                return generateFloorAttempt(floorLevel, targetRooms);
            } catch (IllegalStateException ex) {
                lastFailure = ex;
            }
        }
        throw lastFailure != null ? lastFailure : new IllegalStateException("Failed to generate floor " + floorLevel);
    }

    private WorldMap generateFloorAttempt(int floorLevel, int targetRooms) {
        if (floorLevel == 1) targetRooms = Math.max(5, targetRooms);
        WorldMap map = new WorldMap(floorLevel);
        targetRooms = Math.max(map.getKeysRequired() + 2, targetRooms);
        if (map.getTheme() == FloorTheme.LEVEL_3_OFFICE) targetRooms = Math.max(targetRooms, map.getKeysRequired() + 3);
        int maxInteriorRooms = (WorldMap.GRID_SIZE - 2) * (WorldMap.GRID_SIZE - 2);
        targetRooms = Math.min(targetRooms, maxInteriorRooms);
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
        int walkIterations = 0;
        while (roomPositions.size() < branchTarget && walkIterations++ < MAX_WALK_ITERATIONS) {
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
                    addBranchRoom(map, roomPositions, nx, ny);
                }
            }
        }
        if (roomPositions.size() < branchTarget) {
            fillRemainingBranchRooms(map, roomPositions, branchTarget);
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
            List<SpecimenContainer> specimens = Floor3LayoutBuilder.applySpecimenRoomLayout(spawnRoom);
            ExitTerminal terminal = Floor3LayoutBuilder.applyExitRoomLayout(exitRoom);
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
        return map;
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
                if (++placed == map.getKeysRequired()) {
                    placeFloor1Pistol(map);
                    return;
                }
            }
        }
        throw new IllegalStateException("Không đủ chỗ đặt ba thẻ khóa Floor 1");
    }

    private void placeFloor1Pistol(WorldMap map) {
        Room spawn = map.getSpawnRoom();
        List<Room> adjacentNormal = new ArrayList<>();
        if (spawn != null) {
            for (Direction dir : Direction.values()) {
                Room neighbor = map.getUnlockedNeighbor(spawn, dir);
                if (neighbor != null && neighbor.getRoomType() == Room.RoomType.NORMAL) {
                    adjacentNormal.add(neighbor);
                }
            }
        }
        Collections.shuffle(adjacentNormal, rand);
        Room target = adjacentNormal.stream().findFirst().orElse(null);
        if (target == null) {
            target = map.getRooms().stream()
                    .filter(room -> room.getRoomType() == Room.RoomType.NORMAL)
                    .findFirst()
                    .orElse(null);
        }
        if (target == null) {
            return;
        }
        List<Point> spots = target.findFloorPickupSpots();
        Point pistolSpot = !spots.isEmpty()
                ? spots.get(rand.nextInt(spots.size()))
                : RoomPhysics.choosePickupSpot(target, rand);
        target.getPickups().add(new FirearmPickup(
                new RoomProp("/pickups/weapon/item_pistol.png", pistolSpot.x, pistolSpot.y, 36, 26, false),
                new Pistol(true)));
        placeFloor1Supplies(map, target);
    }

    private void placeFloor1Supplies(WorldMap map, Room pistolRoom) {
        List<Room> rooms = new ArrayList<>();
        for (Room r : map.getRooms()) {
            if (r.getRoomType() == Room.RoomType.NORMAL && r != pistolRoom) {
                rooms.add(r);
            }
        }
        if (rooms.isEmpty()) {
            rooms = map.getRooms().stream()
                    .filter(r -> r.getRoomType() == Room.RoomType.NORMAL)
                    .toList();
            rooms = new ArrayList<>(rooms);
        }
        Collections.shuffle(rooms, rand);
        if (rooms.isEmpty()) {
            return;
        }
        for (int i = 0; i < 3; i++) {
            Room r = rooms.get(i % rooms.size());
            List<Point> spots = r.findFloorPickupSpots();
            Point spot = !spots.isEmpty() ? spots.get(rand.nextInt(spots.size())) : RoomPhysics.choosePickupSpot(r, rand);
            switch (i) {
                case 0 -> r.getPickups().add(new BandagePickup(spot.x, spot.y));
                case 1 -> r.getPickups().add(new KevlarArmorPickup(spot.x, spot.y));
                default -> r.getPickups().add(new AmmoPickup(spot.x, spot.y, 7, AmmoPickup.Kind.PISTOL));
            }
        }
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
            Point keySpot = RoomPhysics.choosePickupSpot(room, rand);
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
            Point antidoteSpot = RoomPhysics.choosePickupSpot(room, rand);
            room.getPickups().add(new AntidotePickup(antidoteSpot.x, antidoteSpot.y));
            if (room.getEnemies().isEmpty()) {
                spawnCreep(room, i % 2 == 0 ? new Wretch() : new Deathmoth(), 2);
            }
        }

        if (!rooms.isEmpty()) {
            Room stimRoom = rooms.get(rand.nextInt(rooms.size()));
            Point stimSpot = RoomPhysics.choosePickupSpot(stimRoom, rand);
            stimRoom.getPickups().add(new LiquidPain(stimSpot.x, stimSpot.y));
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
                Point spot = RoomPhysics.choosePickupSpot(room, rand);
                room.getPickups().add(new NotePickup(spot.x, spot.y, notes.get(placed++), "Đọc mẩu giấy", true));
                if (placed == notes.size()) return;
            }
        }
    }

    private void placeSteamHazards(WorldMap map) {
        for (Room room : map.getRooms()) {
            if (room.getRoomType() == Room.RoomType.SPAWN) continue;
            boolean hasKey = room.getPickups().stream().anyMatch(KeyPickup.class::isInstance);
            int ventsPerWall = hasKey ? 2 : 1;
            List<Rectangle> safeAreas = steamSafeAreas(room);
            for (Direction wall : List.of(Direction.NORTH, Direction.WEST)) {
                placeOppositeSteamVents(room, wall, safeAreas, ventsPerWall);
            }
        }
    }

    private void placeOppositeSteamVents(Room room, Direction wall, List<Rectangle> safeAreas, int count) {
        List<SteamHazard> firstSpots = findSteamVentSpots(room, wall, safeAreas);
        List<SteamHazard> oppositeSpots = findSteamVentSpots(room, wall.opposite(), safeAreas);
        List<SteamHazard> firstVents = new ArrayList<>();
        List<SteamHazard> oppositeVents = new ArrayList<>();

        // Facing vents can share a lane, leaving more room to wait between jets.
        for (SteamHazard spot : firstSpots) {
            if (firstVents.size() == count) break;
            if (distanceToNearestVent(spot, firstVents) < 3 * Room.TILE_SIZE) continue;
            for (SteamHazard opposite : oppositeSpots) {
                if (steamLane(spot) != steamLane(opposite)) continue;
                firstVents.add(spot);
                oppositeVents.add(opposite);
                break;
            }
        }

        fillSteamWall(room, firstSpots, firstVents, count);
        fillSteamWall(room, oppositeSpots, oppositeVents, count);
    }

    private void addBranchRoom(WorldMap map, List<Point> roomPositions, int nx, int ny) {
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

    private void fillRemainingBranchRooms(WorldMap map, List<Point> roomPositions, int branchTarget) {
        for (int pass = 0; pass < 2 && roomPositions.size() < branchTarget; pass++) {
            boolean allowCluster = pass > 0;
            boolean added;
            do {
                added = false;
                List<Point> snapshot = new ArrayList<>(roomPositions);
                Collections.shuffle(snapshot, rand);
                outer:
                for (Point current : snapshot) {
                    List<Direction> dirs = new ArrayList<>(List.of(Direction.values()));
                    Collections.shuffle(dirs, rand);
                    for (Direction dir : dirs) {
                        int nx = current.x + dir.getDx();
                        int ny = current.y + dir.getDy();
                        if (nx >= 1 && nx <= WorldMap.GRID_SIZE - 2
                                && ny >= 1 && ny <= WorldMap.GRID_SIZE - 2
                                && !map.hasRoom(nx, ny)
                                && (allowCluster || (countAdjacentRooms(map, nx, ny) <= 2
                                && !createsSquareCluster(map, nx, ny)))) {
                            addBranchRoom(map, roomPositions, nx, ny);
                            added = true;
                            break outer;
                        }
                    }
                }
            } while (added && roomPositions.size() < branchTarget);
        }
        if (roomPositions.size() < branchTarget) {
            throw new IllegalStateException("Could not place target rooms (" + roomPositions.size() + "/" + branchTarget + ")");
        }
    }

    private void fillSteamWall(Room room, List<SteamHazard> spots, List<SteamHazard> vents, int count) {
        while (vents.size() < count) {
            SteamHazard next = spots.stream()
                    .filter(spot -> !vents.contains(spot))
                    .max(Comparator.comparingInt(spot -> distanceToNearestVent(spot, vents)))
                    .orElse(null);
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
        int length = (sideWall ? right - left + 1 : bottom - top + 1) * tile;
        Direction plumeDir = wall.opposite();
        for (int offset = first; offset <= last; offset++) {
            int x = sideWall ? (wall == Direction.WEST ? left : right) : offset;
            int y = sideWall ? offset : (wall == Direction.NORTH ? top : bottom);
            if (room.getTile(x + wall.getDx(), y + wall.getDy()) != TileType.WALL) continue;

            int nozzleX = x * tile + (wall.getDx() + 1) * tile / 2;
            int nozzleY = y * tile + (wall.getDy() + 1) * tile / 2;
            int clippedLength = clipSteamLength(room, nozzleX, nozzleY, plumeDir, length);
            if (clippedLength < Room.TILE_SIZE) continue;
            SteamHazard hazard = new SteamHazard(nozzleX, nozzleY, plumeDir, clippedLength, rand.nextLong());
            Rectangle plume = hazard.getMaxPlumeBounds();
            if (safeAreas.stream().noneMatch(plume::intersects)) spots.add(hazard);
        }
        Collections.shuffle(spots, rand);
        return spots;
    }

    private static int clipSteamLength(Room room, int nozzleX, int nozzleY, Direction plumeDir, int maxLength) {
        int halfWidth = 10; // Matches SteamHazard.PLUME_WIDTH / 2
        int step = 4;
        boolean horizontal = plumeDir.getDx() != 0;
        int safeLength = 0;
        for (int dist = step; dist <= maxLength; dist += step) {
            int cx = nozzleX + plumeDir.getDx() * dist;
            int cy = nozzleY + plumeDir.getDy() * dist;
            Rectangle frontier = horizontal
                    ? new Rectangle(Math.min(nozzleX + plumeDir.getDx() * safeLength, cx), cy - halfWidth, step, halfWidth * 2)
                    : new Rectangle(cx - halfWidth, Math.min(nozzleY + plumeDir.getDy() * safeLength, cy), halfWidth * 2, step);
            if (room.checkCollision(frontier)) {
                break;
            }
            safeLength = dist;
        }
        return safeLength;
    }

    private List<Rectangle> steamSafeAreas(Room room) {
        List<Rectangle> areas = new ArrayList<>();
        for (Direction door : Direction.values()) {
            if (!room.hasDoor(door)) continue;
            Point spawn = room.getDoorSpawnPosition(door.opposite());
            Rectangle spawnBounds = Player.createMovementBoundsAtOrigin(spawn.x, spawn.y);
            spawnBounds.grow(2, 0); // The movement hitbox moves slightly when the player turns.
            areas.add(spawnBounds);
        }
        if (room.getRoomType() == Room.RoomType.SPAWN) {
            Point spawn = room.getCenterSpawnPosition(Player.DEFAULT_WIDTH, Player.DEFAULT_HEIGHT);
            Rectangle spawnBounds = Player.createMovementBoundsAtOrigin(spawn.x, spawn.y);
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

    private Room reserveFloor3Exit(WorldMap map, Room spawnRoom) {
        Direction direction = Direction.NORTH;
        int exitX = spawnRoom.getGridX() + direction.getDx();
        int exitY = spawnRoom.getGridY() + direction.getDy();
        Room exitRoom = new Room(Room.RoomSize.SCREEN, Room.RoomType.EXIT);
        // Chừa trước cặp phòng Exit–Boss để nhánh ngẫu nhiên không cần đi qua cửa khóa.
        exitRoom.setCleared(true);
        map.addRoom(exitX, exitY, exitRoom);
        map.addRoom(exitX + direction.getDx(), exitY + direction.getDy(),
                new Room(Room.RoomSize.BIG, Room.RoomType.BOSS));
        return exitRoom;
    }

    private void placeFloor3Pickups(WorldMap map) {
        List<Room> rooms = new ArrayList<>();
        for (Room room : map.getRooms()) {
            if (room.getRoomType() == Room.RoomType.NORMAL) rooms.add(room);
        }
        Collections.shuffle(rooms, rand);
        int placed = 0;
        for (int pass = 0; pass < 2 && placed < map.getKeysRequired(); pass++) {
            Collections.shuffle(rooms, rand);
            for (Room room : rooms) {
                List<Point> spots = RoomPhysics.findFloorPickupSpots(room, 4, 4, false);
                if (spots.isEmpty()) {
                    spots = room.findFloorPickupSpots();
                }
                if (!spots.isEmpty()) {
                    Point spot = spots.get(rand.nextInt(spots.size()));
                    room.getPickups().add(new Floor3KeyPickup(spot.x, spot.y, map));
                    if (++placed == map.getKeysRequired()) break;
                }
            }
        }
        if (placed != map.getKeysRequired()) {
            throw new IllegalStateException("Không đủ chỗ đặt khóa an ninh tầng 3");
        }

        if (!rooms.isEmpty()) {
            Room stimRoom = rooms.get(rand.nextInt(rooms.size()));
            List<Point> stimSpots = RoomPhysics.findFloorPickupSpots(stimRoom, 4, 4, false);
            if (stimSpots.isEmpty()) {
                stimSpots = stimRoom.findFloorPickupSpots();
            }
            if (!stimSpots.isEmpty()) {
                Point stimSpot = stimSpots.get(rand.nextInt(stimSpots.size()));
                stimRoom.getPickups().add(new LiquidPain(stimSpot.x, stimSpot.y));
            }
        }

        List<String> noteIds = new ArrayList<>(EXPERIMENT_NOTE_IDS);
        Collections.shuffle(noteIds, rand);
        int notesPlaced = 0;
        for (int pass = 0; pass < 3; pass++) {
            List<Room> noteCandidates = new ArrayList<>(rooms);
            if (pass == 2 && map.getSpawnRoom() != null) {
                noteCandidates.add(map.getSpawnRoom());
            }
            Collections.shuffle(noteCandidates, rand);
            for (Room room : noteCandidates) {
                List<Point> spots = RoomPhysics.findFloorPickupSpots(room, 4, 4, false);
                if (spots.isEmpty()) {
                    spots = room.findFloorPickupSpots();
                }
                if (!spots.isEmpty()) {
                    Point spot = spots.get(rand.nextInt(spots.size()));
                    room.getPickups().add(new NotePickup(spot.x, spot.y, noteIds.get(notesPlaced),
                            "Đọc ghi chú"));
                    if (++notesPlaced == noteIds.size()) return;
                }
            }
        }
        throw new IllegalStateException("Không đủ chỗ đặt ghi chú tầng 3");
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
                                || (r == exitRoom && neighbor.getRoomType() == Room.RoomType.SPAWN)) {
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
        int normalIndex = 0;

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
                List<Enemy> pack = buildCreepPack(floorLevel, normalIndex, r.getRoomSize());
                normalIndex++;
                if (pack.isEmpty()) {
                    r.setCleared(true);
                } else {
                    for (Enemy enemy : pack) {
                        spawnCreep(r, enemy, floorLevel);
                    }
                }
            } else {
                r.setCleared(true);
            }
        }
    }

    private List<Enemy> buildCreepPack(int floorLevel, int normalIndex, Room.RoomSize size) {
        boolean largeRoom = size == Room.RoomSize.BIG;
        boolean smallRoom = size == Room.RoomSize.SMALL;
        List<Enemy> pack = new ArrayList<>();

        switch (floorLevel) {
            case 1 -> {
                if (smallRoom && normalIndex % 3 == 2) {
                    return pack;
                }
                switch (normalIndex % 4) {
                    case 0 -> {
                        pack.add(new Howler());
                        if (!smallRoom) pack.add(new AttackCreep());
                    }
                    case 1 -> {
                        pack.add(new AttackCreep());
                        if (largeRoom) pack.add(new Howler());
                    }
                    case 2 -> {
                        pack.add(new Faceling());
                        if (largeRoom) pack.add(new Stalker());
                    }
                    default -> {
                        pack.add(new Stalker());
                        if (!smallRoom) pack.add(new Howler());
                    }
                }
            }
            case 2 -> {
                switch (normalIndex % 5) {
                    case 0 -> {
                        pack.add(new Wretch());
                        if (!smallRoom) pack.add(new Deathmoth());
                    }
                    case 1 -> {
                        pack.add(new ScaldHound());
                        if (!smallRoom) pack.add(new AttackCreep());
                    }
                    case 2 -> {
                        pack.add(new Clump());
                        if (!smallRoom) pack.add(new Deathmoth());
                    }
                    case 3 -> {
                        pack.add(new Wretch());
                        if (!smallRoom) pack.add(new ScaldHound());
                    }
                    default -> {
                        pack.add(new Deathmoth());
                        if (!smallRoom) pack.add(new Clump());
                    }
                }
                if (largeRoom) {
                    pack.add(normalIndex % 2 == 0 ? new ScaldHound() : new AttackCreep());
                }
            }
            case 3 -> {
                switch (normalIndex % 5) {
                    case 0 -> {
                        pack.add(new AttackCreep());
                        pack.add(new Faceling());
                    }
                    case 1 -> {
                        pack.add(new Stalker());
                        pack.add(new Clump());
                    }
                    case 2 -> {
                        pack.add(new Duck());
                        if (largeRoom) pack.add(new Stalker());
                    }
                    case 3 -> {
                        pack.add(new Wretch());
                        pack.add(new Faceling());
                    }
                    default -> {
                        pack.add(new Clump());
                        pack.add(new AttackCreep());
                    }
                }
                if (largeRoom && normalIndex % 5 != 2) {
                    pack.add(new Stalker());
                }
            }
            default -> {}
        }
        return pack;
    }

    private void spawnCreep(Room room, Enemy creep, int floorLevel) {
        if (creep instanceof Creep c) {
            c.setDropAmmoKind(AmmoPickup.Kind.forFloor(floorLevel));
        }
        Point center = room.getCenterSpawnPosition(creep.getWidth(), creep.getHeight());
        Point spawnPoint = room.findFreePosition(creep, center.x, center.y, room.getEnemies());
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
        List<String> floor3Notes = floorLevel == 3
                ? new ArrayList<>(List.of("shift_log", "lost_memo"))
                : List.of();
        if (floorLevel == 3) {
            Collections.shuffle(floor3Notes, rand);
        }

        for (Room r : map.getRooms()) {
            switch (theme) {
                case LEVEL_0_LOBBY -> Floor1LayoutBuilder.applyLayout(r, rand, map);
                case LEVEL_2_PIPEDREAM -> Floor2LayoutBuilder.applyLayout(r, rand, ammoKind, map);
                case LEVEL_3_OFFICE -> Floor3LayoutBuilder.applyLayout(r, rand, ammoKind, map, floor3Notes);
            }
        }
    }

    private void populateLights(WorldMap map) {
        FloorTheme theme = map.getTheme();
        for (Room r : map.getRooms()) {
            if (theme == FloorTheme.LEVEL_3_OFFICE && r.getRoomType() == Room.RoomType.SPAWN) continue;
            int wallY = (r.getPadY() + 2) * Room.TILE_SIZE;
            boolean isBoss = r.getRoomType() == Room.RoomType.BOSS;
            boolean nearBoss = map.isConnectedToBoss(r);

            double[] wallLightXs = PropPlacementHelper.getNorthWallLightPixelXs(r);
            for (int i = 0; i < wallLightXs.length; i++) {
                double lightX = wallLightXs[i];
                int tileX = PropPlacementHelper.toWallLightTileX(lightX);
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

            if (theme == FloorTheme.LEVEL_3_OFFICE && r.getRoomType() == Room.RoomType.EXIT) {
                continue;
            }
            int innerLeftPx = (r.getPadX() + 2) * Room.TILE_SIZE;
            int innerTopPx = (r.getPadY() + 4) * Room.TILE_SIZE;
            int innerWidthTiles = r.getWidth() - (r.getPadX() + 2) * 2;
            int innerWidthPx = innerWidthTiles * Room.TILE_SIZE;
            int innerHeightTiles = r.getHeight() - (r.getPadY() + 4) - (r.getPadY() + 2);
            int innerHeightPx = innerHeightTiles * Room.TILE_SIZE;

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
