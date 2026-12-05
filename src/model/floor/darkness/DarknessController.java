package model.floor.darkness;

import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import map.Direction;
import map.FloorTheme;
import map.Room;
import map.WorldMap;
import model.floor.FloorMechanic;
import model.player.Player;
import model.lighting.LightSource;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Manages the Floor 1 darkness/blackout cycle: flickering warning, safe light zones,
 * door gating, blackout damage & jumpscare, Smiler placement, and floor key relocation.
 */
public final class DarknessController implements FloorMechanic {
    private static final int APPLICABLE_FLOOR = FloorTheme.LEVEL_0_LOBBY.getFloorLevel();
    private static final int NORMAL_MIN_SECONDS = 17;
    private static final int NORMAL_MAX_SECONDS = 20;
    private static final double WARNING_SECONDS = 4.0;
    private static final double DARKNESS_SECONDS = 5.0;
    private static final double RECOVERY_SECONDS = 1.0;
    private static final double JUMPSCARE_SECONDS = 1.0;
    private static final double REACTION_MARGIN_SECONDS = 0.5;
    private static final double DOOR_WARNING_SECONDS = 0.9;
    private static final double PREFERRED_WALK_RATIO = 0.65;
    private static final double LAMP_SNAP_DISTANCE = 25.0;

    private static final int DARKNESS_DAMAGE = 15;
    private static final double DARKNESS_DAMAGE_INTERVAL = 0.5;
    private static final int WALK_UPDATES_PER_SECOND = 50;
    private static final int SAFE_RADIUS = 96;

    private final Random random;
    private final DarknessKeyRelocator keyRelocator;
    private final Map<Room, SafeZone> zones = new HashMap<>();
    private final Map<Room, List<Point>> smilers = new HashMap<>();

    private DarknessState state;
    private double elapsed;
    private double duration;
    private double doorWarning;
    private double darknessDamageCooldown;
    private double jumpscareElapsed = -1;
    private boolean warningJustStarted;

    public DarknessController() {
        this(new Random());
    }

    public DarknessController(Random random) {
        this.random = random;
        this.keyRelocator = new DarknessKeyRelocator(new Random(random.nextLong()));
        reset();
    }

    public void reset() {
        jumpscareElapsed = -1;
        warningJustStarted = false;
        startNormal(NORMAL_MIN_SECONDS, NORMAL_MAX_SECONDS);
    }

    public boolean applies(int floor, Room room) {
        return floor == APPLICABLE_FLOOR && room != null && room.getRoomType() == Room.RoomType.NORMAL;
    }

    public boolean isThreatening(int floor, Room room) {
        return applies(floor, room)
                && (state == DarknessState.WARNING || state == DarknessState.DARKNESS);
    }

    public boolean isBlackout(int floor, Room room) {
        return applies(floor, room) && state == DarknessState.DARKNESS;
    }

    @Override
    public void update(WorldMap world, Player player, double seconds) {
        if (GameClock.isClockPaused()) {
            return;
        }
        warningJustStarted = false;
        Room room = world.getCurrentRoom();
        if (world.getFloorLevel() != APPLICABLE_FLOOR || room == null || player.isDead()) {
            return;
        }
        boolean inNormalRoom = applies(world.getFloorLevel(), room);
        // Pause idle timer inside SPAWN/BOSS so blackouts do not start immediately,
        // but continue active warning/darkness/recovery cycles to prevent Spawn door soft-locks.
        if (!inNormalRoom && state == DarknessState.NORMAL) {
            return;
        }
        DarknessState previous = state;
        elapsed += seconds;
        doorWarning = Math.max(0, doorWarning - seconds);
        if (state == DarknessState.DARKNESS) {
            darknessDamageCooldown = Math.max(0, darknessDamageCooldown - seconds);
        }
        if (elapsed < duration) {
            return;
        }
        advancePhase(world, room, player);
        warningJustStarted = inNormalRoom && previous != DarknessState.WARNING && state == DarknessState.WARNING;
    }

    @Override
    public boolean checkImmediateDanger(WorldMap world, Room room, Player player) {
        int floor = world.getFloorLevel();
        if (!isBlackout(floor, room) || player.isDead() || isPlayerSafe(room, player)) {
            return false;
        }
        if (darknessDamageCooldown > 0) {
            return false;
        }
        darknessDamageCooldown = DARKNESS_DAMAGE_INTERVAL;
        if (player.getHp() <= DARKNESS_DAMAGE) {
            jumpscareElapsed = 0;
            SoundService.play(SoundId.BOSS4_ROAR);
            player.dieSilently();
            return true;
        }
        player.takeDirectDamage(DARKNESS_DAMAGE);
        return false;
    }

    @Override
    public boolean canEnterRoom(Room destination, Direction direction, Player player) {
        if (state == DarknessState.DARKNESS) {
            return blockDoor();
        }
        if (state != DarknessState.WARNING || !applies(APPLICABLE_FLOOR, destination)) {
            return true;
        }

        Rectangle feet = RoomWalkability.getDoorMovementBounds(destination, direction, player);
        double budget = duration - elapsed - REACTION_MARGIN_SECONDS;
        SafeZone zone = zones.get(destination);
        if (zone != null && zone.contains(feet.getCenterX(), feet.getCenterY())) {
            return true;
        }
        if (budget <= 0) {
            return blockDoor();
        }
        if (zone == null) {
            if (prepareZone(destination, feet, player.getSpeed(), budget)) {
                return true;
            }
        } else {
            int maxWalk = walkingDistance(player.getSpeed(), budget);
            for (Point point : RoomWalkability.findWalkablePoints(destination, feet, maxWalk).keySet()) {
                if (zone.contains(point.x, point.y)) {
                    return true;
                }
            }
        }
        return blockDoor();
    }

    @Override
    public boolean isHandlingDeath() {
        return jumpscareElapsed >= 0;
    }

    @Override
    public boolean advanceDeathHandling(double seconds) {
        if (!isHandlingDeath()) {
            return false;
        }
        jumpscareElapsed += seconds;
        return jumpscareElapsed >= JUMPSCARE_SECONDS;
    }

    @Override
    public boolean shouldInterruptNote() {
        return warningJustStarted;
    }

    @Override
    public boolean suppressesAmbushEnemies(Room room) {
        return isThreatening(APPLICABLE_FLOOR, room);
    }

    private void advancePhase(WorldMap world, Room room, Player player) {
        boolean inNormalRoom = applies(world.getFloorLevel(), room);
        switch (state) {
            case NORMAL -> {
                double walkBudget = WARNING_SECONDS - REACTION_MARGIN_SECONDS;
                if (inNormalRoom && prepareZone(room, player.getMovementBounds(), player.getSpeed(), walkBudget)) {
                    enter(DarknessState.WARNING, WARNING_SECONDS);
                    SoundService.play(SoundId.WORLD_VHS_TRANSITION);
                } else {
                    startNormal(NORMAL_MIN_SECONDS, NORMAL_MAX_SECONDS);
                }
            }
            case WARNING -> {
                if (inNormalRoom) {
                    // Place apparitions only once the normal room lights shut off.
                    smilers.put(room, SmilerPlacement.choosePositions(room, zones.get(room), random));
                    keyRelocator.relocateIfPresent(world, room, player);
                    SoundService.play(SoundId.BOSS_SWISH);
                }
                darknessDamageCooldown = 0;
                enter(DarknessState.DARKNESS, DARKNESS_SECONDS);
            }
            case DARKNESS -> {
                zones.clear();
                smilers.clear();
                enter(DarknessState.RECOVERY, RECOVERY_SECONDS);
            }
            case RECOVERY -> startNormal(NORMAL_MIN_SECONDS, NORMAL_MAX_SECONDS);
        }
    }

    private boolean blockDoor() {
        doorWarning = DOOR_WARNING_SECONDS;
        return false;
    }

    public boolean isPlayerSafe(Room room, Player player) {
        Rectangle feet = player.getMovementBounds();
        SafeZone zone = zones.get(room);
        return zone != null && zone.contains(feet.getCenterX(), feet.getCenterY());
    }

    private boolean prepareZone(Room room, Rectangle feet, int speed, double budget) {
        Map<Point, Integer> distances = RoomWalkability.findWalkablePoints(
                room, feet, walkingDistance(speed, budget));
        List<Point> candidates = selectCandidatePoints(distances, walkingDistance(speed, budget * PREFERRED_WALK_RATIO));
        if (candidates.isEmpty()) {
            return false;
        }

        List<Point> nearLamps = findPointsNearLamps(room, candidates);
        List<Point> pool = nearLamps.isEmpty() ? candidates : nearLamps;
        Point center = pool.get(random.nextInt(pool.size()));
        zones.put(room, new SafeZone(room, center.x, center.y, SAFE_RADIUS));
        return true;
    }

    private static List<Point> selectCandidatePoints(Map<Point, Integer> distances, int preferredDistance) {
        List<Point> far = new ArrayList<>();
        List<Point> near = new ArrayList<>();
        for (Map.Entry<Point, Integer> entry : distances.entrySet()) {
            if (entry.getValue() >= preferredDistance) {
                far.add(entry.getKey());
            } else {
                near.add(entry.getKey());
            }
        }
        return far.isEmpty() ? near : far;
    }

    private static List<Point> findPointsNearLamps(Room room, List<Point> candidates) {
        List<Point> nearLamps = new ArrayList<>();
        for (LightSource lamp : room.getLights()) {
            Point nearest = null;
            double bestDistance = LAMP_SNAP_DISTANCE;
            for (Point point : candidates) {
                double distance = point.distance(lamp.getWorldX(), lamp.getWorldY());
                if (distance < bestDistance) {
                    bestDistance = distance;
                    nearest = point;
                }
            }
            if (nearest != null) {
                nearLamps.add(nearest);
            }
        }
        return nearLamps;
    }

    private static int walkingDistance(int speed, double seconds) {
        return (int) (speed * WALK_UPDATES_PER_SECOND * seconds);
    }

    private void startNormal(int minSeconds, int maxSeconds) {
        zones.clear();
        smilers.clear();
        doorWarning = 0;
        darknessDamageCooldown = 0;
        enter(DarknessState.NORMAL, random.nextInt(minSeconds, maxSeconds + 1));
    }

    private void enter(DarknessState next, double seconds) {
        state = next;
        duration = seconds;
        elapsed = 0;
    }

    public float getRoomPower() {
        if (state == DarknessState.DARKNESS) {
            return 0f;
        }
        if (state == DarknessState.RECOVERY) {
            return duration <= 0.0 ? 1f : (float) Math.max(0.0, Math.min(1.0, elapsed / duration));
        }
        if (state != DarknessState.WARNING) {
            return 1f;
        }
        double phase = elapsed * (1.5 + 0.28 * elapsed);
        double pulse = phase - Math.floor(phase);
        return pulse > 0.66 && pulse < 0.89 ? 0f : 1f;
    }

    public float getJumpscareProgress() {
        return (float) Math.min(1.0, jumpscareElapsed / JUMPSCARE_SECONDS);
    }

    @Override
    public float getDeathOverlayProgress() {
        return isHandlingDeath() ? getJumpscareProgress() : -1f;
    }

    @Override
    public LightingView getLightingView(int floorLevel, Room room) {
        if (!isActive() || !applies(floorLevel, room)) {
            return LightingView.DEFAULT;
        }
        boolean blackout = state == DarknessState.DARKNESS;
        return new LightingView(
                blackout,
                getRoomPower(),
                zones.get(room),
                blackout ? getSmilers(room) : List.of(),
                doorWarning > 0
        );
    }

    public DarknessState getState() {
        return state;
    }

    public boolean isActive() {
        return state != DarknessState.NORMAL;
    }

    public boolean showDoorWarning() {
        return doorWarning > 0;
    }

    public SafeZone getSafeZone(Room room) {
        return zones.get(room);
    }

    public List<Point> getSmilers(Room room) {
        return smilers.getOrDefault(room, List.of());
    }
}
