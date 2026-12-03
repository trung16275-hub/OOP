package game;

import map.Direction;
import map.Room;
import map.TileType;
import map.WorldMap;
import model.pickup.FloorKeyPickup;
import model.pickup.Pickup;
import model.player.Player;
import screens.lighting.LightSource;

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

public final class DarknessController {
    private static final int FIRST_NORMAL_MIN = 3;
    private static final int FIRST_NORMAL_MAX = 5;
    private static final int NORMAL_MIN = 5;
    private static final int NORMAL_MAX = 8;
    private static final double WARNING_SECONDS = 2;
    private static final double DARKNESS_SECONDS = 10;
    private static final double RECOVERY_SECONDS = 1;
    private static final double JUMPSCARE_SECONDS = 1;
    private static final double REACTION_MARGIN_SECONDS = 0.5;
    private static final int WALK_UPDATES_PER_SECOND = 50;
    private static final int STEP = 8;
    private static final int SAFE_RADIUS = 64;
    private static final int MAX_SMILERS = 36;
    private static final int SMILER_SPACING = 52;
    private static final int KEY_RELOCATION_RANGE = 2;

    private final Random random;
    private final Random keyRandom = new Random();
    private final Map<Room, SafeZone> zones = new HashMap<>();
    private final Map<Room, List<Point>> smilers = new HashMap<>();
    private DarknessState state;
    private double elapsed;
    private double duration;
    private double doorWarning;
    private double jumpscareElapsed = -1;

    public DarknessController() { this(new Random()); }

    public DarknessController(Random random) {
        this.random = random;
        reset();
    }

    public void reset() {
        jumpscareElapsed = -1;
        startNormal(FIRST_NORMAL_MIN, FIRST_NORMAL_MAX);
    }

    public boolean applies(int floor, Room room) {
        return floor == 1 && room.getRoomType() == Room.RoomType.NORMAL;
    }

    public void update(WorldMap world, Player player, double seconds) {
        Room room = world.getCurrentRoom();
        if (!applies(world.getFloorLevel(), room) || player.isDead()) return;
        elapsed += seconds;
        doorWarning = Math.max(0, doorWarning - seconds);
        if (elapsed < duration) return;
        switch (state) {
            case NORMAL -> {
                if (prepareZone(room, player.getMovementBounds(), player.getSpeed(),
                        WARNING_SECONDS - REACTION_MARGIN_SECONDS)) {
                    enter(DarknessState.WARNING, WARNING_SECONDS);
                } else {
                    startNormal(NORMAL_MIN, NORMAL_MAX);
                }
            }
            case WARNING -> {
                // Ảo ảnh chỉ được đặt sau khi các đèn thường tắt.
                smilers.put(room, chooseSmilers(room, zones.get(room)));
                enter(DarknessState.DARKNESS, DARKNESS_SECONDS);
                relocateKey(world, room, player);
            }
            case DARKNESS -> {
                zones.clear();
                smilers.clear();
                enter(DarknessState.RECOVERY, RECOVERY_SECONDS);
            }
            case RECOVERY -> startNormal(NORMAL_MIN, NORMAL_MAX);
        }
    }

    private void relocateKey(WorldMap world, Room room, Player player) {
        FloorKeyPickup key = findFloorKey(room);
        if (key == null || !key.canRelocate()) return;

        Map<Room, Set<Direction>> nearby = findNearbyRooms(world, room);
        List<Room> destinations = new ArrayList<>(nearby.keySet());
        Collections.shuffle(destinations, keyRandom);
        for (Room target : destinations) {
            if (target.getRoomType() != Room.RoomType.NORMAL || findFloorKey(target) != null) continue;
            Point spot = findKeyPosition(target, nearby.get(target), player);
            if (spot == null) continue;

            // Chỉ chuyển thẻ sau khi đã tìm được phòng và ô sàn phù hợp.
            room.getPickups().remove(key);
            target.getPickups().add(key);
            key.relocateTo(spot.x, spot.y);
            return;
        }
    }

    private FloorKeyPickup findFloorKey(Room room) {
        for (Pickup pickup : room.getPickups()) {
            if (pickup instanceof FloorKeyPickup key) return key;
        }
        return null;
    }

    private Map<Room, Set<Direction>> findNearbyRooms(WorldMap world, Room origin) {
        Map<Room, Set<Direction>> entrances = new HashMap<>();
        ArrayDeque<Room> queue = new ArrayDeque<>();
        queue.add(origin);
        // BFS theo từng lớp cửa, bỏ qua phòng boss kể cả khi dùng làm lối đi.
        for (int depth = 0; depth < KEY_RELOCATION_RANGE && !queue.isEmpty(); depth++) {
            int roomsAtDepth = queue.size();
            for (int i = 0; i < roomsAtDepth; i++) {
                Room current = queue.remove();
                for (Direction direction : Direction.values()) {
                    Room next = world.getUnlockedNeighbor(current, direction);
                    if (next == null || next == origin || next.getRoomType() == Room.RoomType.BOSS) continue;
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

    private Point findKeyPosition(Room room, Set<Direction> entrances, Player player) {
        List<Point> spots = room.findFloorPickupSpots();
        if (spots.isEmpty()) return null;

        Set<Point> reachableTiles = new HashSet<>();
        // Dùng hitbox chân để kiểm tra đường đi từ cửa đến ô đặt thẻ.
        for (Direction direction : entrances) {
            Rectangle feet = getDoorMovementBounds(room, direction, player);
            for (Point point : walkablePoints(room, feet, Integer.MAX_VALUE).keySet()) {
                reachableTiles.add(toTile(point));
            }
        }
        spots.removeIf(spot -> !reachableTiles.contains(toTile(spot)));
        return spots.isEmpty() ? null : spots.get(keyRandom.nextInt(spots.size()));
    }

    private Point toTile(Point point) {
        return new Point(point.x / Room.TILE_SIZE, point.y / Room.TILE_SIZE);
    }

    public boolean canEnter(Room destination, Direction direction, Player player) {
        if (state == DarknessState.DARKNESS) return blockDoor();
        if (state != DarknessState.WARNING || !applies(1, destination)) return true;
        Rectangle feet = getDoorMovementBounds(destination, direction, player);
        double budget = duration - elapsed - REACTION_MARGIN_SECONDS;
        SafeZone zone = zones.get(destination);
        if (zone != null && zone.contains(feet.getCenterX(), feet.getCenterY())) return true;
        if (budget <= 0) return blockDoor();
        if (zone == null) {
            if (prepareZone(destination, feet, player.getSpeed(), budget)) return true;
        } else {
            for (Point point : walkablePoints(destination, feet, walkingDistance(player.getSpeed(), budget)).keySet()) {
                if (zone.contains(point.x, point.y)) return true;
            }
        }
        return blockDoor();
    }

    private Rectangle getDoorMovementBounds(Room room, Direction direction, Player player) {
        Point spawn = room.getDoorSpawnPosition(direction);
        Rectangle feet = player.getMovementBounds();
        feet.translate(spawn.x - (int) Math.round(player.getX()), spawn.y - (int) Math.round(player.getY()));
        return feet;
    }

    private boolean blockDoor() {
        doorWarning = 0.9;
        return false;
    }

    public boolean checkDarknessDeath(int floor, Room room, Player player) {
        if (state != DarknessState.DARKNESS || !applies(floor, room) || player.isDead() || isPlayerSafe(room, player)) {
            return false;
        }
        jumpscareElapsed = 0;
        player.dieSilently();
        return true;
    }

    public boolean isPlayerSafe(Room room, Player player) {
        Rectangle feet = player.getMovementBounds();
        SafeZone zone = zones.get(room);
        return zone != null && zone.contains(feet.getCenterX(), feet.getCenterY());
    }

    private boolean prepareZone(Room room, Rectangle feet, int speed, double budget) {
        Map<Point, Integer> distances = walkablePoints(room, feet, walkingDistance(speed, budget));
        List<Point> far = new ArrayList<>();
        List<Point> near = new ArrayList<>();
        int preferred = walkingDistance(speed, budget * 0.65);
        for (Map.Entry<Point, Integer> step : distances.entrySet()) {
            if (step.getValue() >= preferred) far.add(step.getKey());
            else near.add(step.getKey());
        }
        List<Point> candidates = far.isEmpty() ? near : far;
        if (candidates.isEmpty()) return false;
        List<Point> nearLamps = new ArrayList<>();
        for (LightSource lamp : room.getLights()) {
            Point nearest = null;
            double best = 25;
            for (Point point : candidates) {
                double distance = point.distance(lamp.getWorldX(), lamp.getWorldY());
                if (distance < best) {
                    best = distance;
                    nearest = point;
                }
            }
            if (nearest != null) nearLamps.add(nearest);
        }
        if (!nearLamps.isEmpty()) candidates = nearLamps;
        Point center = candidates.get(random.nextInt(candidates.size()));
        zones.put(room, new SafeZone(room, center.x, center.y, SAFE_RADIUS));
        return true;
    }

    private int walkingDistance(int speed, double seconds) {
        return (int) (speed * WALK_UPDATES_PER_SECOND * seconds);
    }

    private Map<Point, Integer> walkablePoints(Room room, Rectangle feet, int limit) {
        Map<Point, Integer> distances = new HashMap<>();
        if (room.checkCollision(feet)) return distances;
        Point start = new Point((int) feet.getCenterX(), (int) feet.getCenterY());
        ArrayDeque<Point> queue = new ArrayDeque<>();
        queue.add(start);
        distances.put(start, 0);
        // BFS kiểm tra toàn bộ hitbox chân ở mỗi bước, kể cả khi đi vòng qua cột.
        while (!queue.isEmpty()) {
            Point point = queue.remove();
            int distance = distances.get(point) + STEP;
            if (distance > limit) continue;
            for (Direction direction : Direction.values()) {
                Point next = new Point(point.x + STEP * direction.getDx(), point.y + STEP * direction.getDy());
                if (distances.containsKey(next)) continue;
                Rectangle bounds = new Rectangle(feet);
                bounds.translate(next.x - start.x, next.y - start.y);
                if (bounds.x < 0 || bounds.y < 0 || bounds.getMaxX() > room.getWidth() * Room.TILE_SIZE
                        || bounds.getMaxY() > room.getHeight() * Room.TILE_SIZE || room.checkCollision(bounds)) continue;
                distances.put(next, distance);
                queue.add(next);
            }
        }
        return distances;
    }

    private List<Point> chooseSmilers(Room room, SafeZone zone) {
        List<Point> nearLight = new ArrayList<>();
        List<Point> corners = new ArrayList<>();
        List<Point> floor = new ArrayList<>();
        for (int y = 1; y < room.getHeight() - 1; y++) {
            for (int x = 1; x < room.getWidth() - 1; x++) {
                if (room.getTile(x, y) != TileType.FLOOR || room.isInDoorCorridor(x, y)) continue;
                Point point = new Point(x * Room.TILE_SIZE + 16, y * Room.TILE_SIZE + 16);
                double distance = point.distance(zone.getX(), zone.getY());
                if (distance < zone.getRadius() + 30
                        || room.checkCollision(new Rectangle(point.x - 23, point.y - 15, 46, 30))) continue;
                if (distance <= zone.getRadius() + 145) nearLight.add(point);
                else if (room.isTileSolid(x - 1, y) || room.isTileSolid(x + 1, y)
                        || room.isTileSolid(x, y - 1) || room.isTileSolid(x, y + 1)) corners.add(point);
                else floor.add(point);
            }
        }
        Collections.shuffle(nearLight, random);
        Collections.shuffle(corners, random);
        Collections.shuffle(floor, random);
        // Rải mặt quanh rìa vùng sáng trước để thấy chúng từ nơi trú.
        nearLight.addAll(corners);
        nearLight.addAll(floor);
        List<Point> chosen = new ArrayList<>();
        for (Point candidate : nearLight) {
            boolean spaced = true;
            for (Point point : chosen) {
                if (candidate.distanceSq(point) < SMILER_SPACING * SMILER_SPACING) {
                    spaced = false;
                    break;
                }
            }
            if (spaced) {
                chosen.add(candidate);
                if (chosen.size() == MAX_SMILERS) break;
            }
        }
        return List.copyOf(chosen);
    }

    private void startNormal(int minSeconds, int maxSeconds) {
        zones.clear();
        smilers.clear();
        doorWarning = 0;
        enter(DarknessState.NORMAL, random.nextInt(minSeconds, maxSeconds + 1));
    }

    private void enter(DarknessState next, double seconds) {
        state = next;
        duration = seconds;
        elapsed = 0;
    }

    public float getRoomPower() {
        if (state == DarknessState.DARKNESS) return 0f;
        if (state != DarknessState.WARNING) return 1f;
        double phase = elapsed * (1.5 + 0.28 * elapsed);
        double pulse = phase - Math.floor(phase);
        return pulse > 0.66 && pulse < 0.89 ? 0f : 1f;
    }

    public boolean isJumpscare() { return jumpscareElapsed >= 0; }
    public boolean updateJumpscare(double seconds) {
        if (!isJumpscare()) return false;
        jumpscareElapsed += seconds;
        return jumpscareElapsed >= JUMPSCARE_SECONDS;
    }
    public float getJumpscareProgress() { return (float) Math.min(1, jumpscareElapsed / JUMPSCARE_SECONDS); }
    public DarknessState getState() { return state; }
    public boolean isActive() { return state != DarknessState.NORMAL; }
    public boolean showDoorWarning() { return doorWarning > 0; }
    public SafeZone getSafeZone(Room room) { return zones.get(room); }
    public List<Point> getSmilers(Room room) { return smilers.getOrDefault(room, List.of()); }
}
