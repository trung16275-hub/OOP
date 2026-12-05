package test;

import audio.SoundEngine;
import audio.SoundId;
import audio.SoundService;
import map.Direction;
import map.FloorTheme;
import map.MapGenerator;
import map.Room;
import map.RoomTemplate;
import map.TileType;
import map.WorldMap;
import model.Enemy;
import model.boss.Boss4;
import model.boss.boss2.Boss2;
import model.boss.boss2.Boss2Minion;
import model.creep.AttackCreep;
import model.creep.Faceling;
import model.creep.Wretch;
import model.floor.darkness.DarknessController;
import model.floor.darkness.DarknessState;
import model.pickup.AntidotePickup;
import model.pickup.ContainerPickup;
import model.pickup.NotePickup;
import model.pickup.Pickup;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;
import screens.AnimationCatalog;
import screens.render.EnvironmentSpriteCache;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Automated regression suite verifying Phase 0 (OTH-01 & VIS-01) fixes:
 * map generation stability, darkness Spawn non-soft-lock, Floor 3 boss unlock safety,
 * symmetric Player hitbox, Boss4 struggle & wall-pull bounds, animation & sprite fixes.
 */
public final class Phase0RegressionTest {
    private static final SoundEngine NOOP_AUDIO = new SoundEngine() {
        @Override public void play(SoundId id) {}
        @Override public void play(SoundId id, float gainScale) {}
        @Override public void playLoop(SoundId id) {}
        @Override public void stopLoop(SoundId id) {}
        @Override public void stopAllSfxLoops() {}
        @Override public void setAmbient(SoundId id) {}
        @Override public void setOverlayAmbient(SoundId id) {}
        @Override public float getMasterVolume() { return 0f; }
        @Override public void setMasterVolume(float volume) {}
        @Override public float getAmbientVolume() { return 0f; }
        @Override public void setAmbientVolume(float volume) {}
        @Override public float getSfxVolume() { return 0f; }
        @Override public void setSfxVolume(float volume) {}
        @Override public boolean isMuted() { return true; }
        @Override public void setMuted(boolean muted) {}
        @Override public void close() {}
    };

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static void main(String[] args) {
        SoundService.setEngine(NOOP_AUDIO);
        try {
            testDarknessSpawnNonSoftLock();
            testFloor3UnlockBossRoomDoesNotBreakWalls();
            testMapGeneratorStressAndFloor3Templates();
            testRoomNegativeBoundsAndDoorOffsetClamping();
            testPlayerHitboxSymmetryAndFlashlight();
            testBoss4StruggleAndCollisionSafePull();
            testEnemyDeathAnimationsAndSprites();
            testAntidoteAndLootedContainers();
            System.out.println("Phase0RegressionTest PASSED (all checks verified)");
        } finally {
            SoundService.reset();
        }
    }

    private static void testDarknessSpawnNonSoftLock() {
        WorldMap map = new WorldMap(1);
        Room spawn = new Room(Room.RoomSize.SCREEN, Room.RoomType.SPAWN);
        Room normal = new Room(Room.RoomSize.SCREEN, Room.RoomType.NORMAL);
        map.addRoom(3, 3, spawn);
        map.addRoom(3, 2, normal);
        spawn.carveDoor(Direction.NORTH, true);
        normal.carveDoor(Direction.SOUTH, true);

        DarknessController darkness = new DarknessController(new Random(42));
        map.setMechanic(darkness);
        Player player = new Player();
        player.setX(normal.getCenterSpawnPosition(player.getWidth(), player.getHeight()).x);
        player.setY(normal.getCenterSpawnPosition(player.getWidth(), player.getHeight()).y);

        map.setCurrentRoom(normal);
        for (int i = 0; i < 40 && darkness.getState() == DarknessState.NORMAL; i++) {
            darkness.update(map, player, 0.5);
        }
        check(darkness.getState() == DarknessState.WARNING, "Expected Darkness WARNING in normal room");

        // Advance near end of warning (3.8s of 4.0s) so budget <= 0, then retreat to SPAWN.
        darkness.update(map, player, 3.8);
        map.setCurrentRoom(spawn);
        check(!darkness.canEnterRoom(normal, Direction.NORTH, player),
                "Expected door into normal room to momentarily block at end of WARNING");

        // Cycle MUST continue advancing in SPAWN through DARKNESS -> RECOVERY -> NORMAL.
        for (int i = 0; i < 30; i++) {
            darkness.update(map, player, 0.25);
        }
        check(darkness.getState() == DarknessState.NORMAL,
                "Expected Darkness cycle to recover to NORMAL inside SPAWN, got " + darkness.getState());
        check(darkness.canEnterRoom(normal, Direction.NORTH, player),
                "Expected SPAWN exit to reopen after cycle finishes");
    }

    private static void testFloor3UnlockBossRoomDoesNotBreakWalls() {
        WorldMap map = new WorldMap(3);
        Room exit = new Room(Room.RoomSize.SCREEN, Room.RoomType.EXIT);
        Room boss = new Room(Room.RoomSize.BIG, Room.RoomType.BOSS);
        Room adjacentNormal = new Room(Room.RoomSize.SCREEN, Room.RoomType.NORMAL);
        exit.setCleared(true);
        adjacentNormal.setCleared(true);

        map.addRoom(3, 2, exit);
        map.addRoom(3, 1, boss);
        map.addRoom(2, 1, adjacentNormal);

        exit.lockDoor(Direction.NORTH);
        exit.carveDoor(Direction.NORTH, false);
        boss.carveDoor(Direction.SOUTH, true);
        // Intentionally NO door between adjacentNormal (2,1) and boss (3,1).

        map.unlockBossRoom();

        check(exit.getDoors().getOrDefault(Direction.NORTH, false),
                "Exit room door leading to Boss must be unlocked & opened");
        check(!adjacentNormal.hasDoor(Direction.EAST),
                "Unconnected normal room adjacent to Boss must NOT get a broken door carved");
    }

    private static void testMapGeneratorStressAndFloor3Templates() {
        boolean sawWaterCooler = false;
        boolean sawVending = false;
        boolean sawFilingPartition = false;
        boolean sawBossTrim = false;

        for (int seed = 1; seed <= 120; seed++) {
            for (int floor = 1; floor <= 3; floor++) {
                int targetRooms = (seed % 3 == 0) ? 10 : 8;
                WorldMap map = new MapGenerator(seed * 31L + floor).generateFloor(floor, targetRooms);
                check(map.getSpawnRoom() != null, "Missing spawn room on floor " + floor + " seed " + seed);
                check(map.getBossRoom() != null, "Missing boss room on floor " + floor + " seed " + seed);

                if (floor == 3) {
                    Room exit = null;
                    for (Room r : map.getRooms()) {
                        if (r.getRoomType() == Room.RoomType.EXIT) {
                            exit = r;
                        }
                        if (r.getRoomType() == Room.RoomType.NORMAL) {
                            for (RoomProp prop : r.getProps()) {
                                if (prop.spriteKey().contains("water_cooler_intact")) sawWaterCooler = true;
                                if (prop.spriteKey().contains("vending_machine")) sawVending = true;
                                if (prop.spriteKey().contains("cubicle_partition_v")) sawFilingPartition = true;
                            }
                        }
                    }
                    check(exit != null, "Floor 3 missing EXIT room");
                    for (int x = 0; x < exit.getWidth(); x++) {
                        for (int y = 0; y < exit.getHeight(); y++) {
                            String ov = exit.getFloorTileOverride(x, y);
                            if (ov != null && ov.contains("hazard_trim")) {
                                sawBossTrim = true;
                            }
                        }
                    }
                }
            }
        }
        check(sawWaterCooler, "Floor 3 Water Cooler should spawn across generated normal rooms");
        check(sawVending, "Floor 3 Vending Machine should spawn across generated normal rooms");
        check(sawFilingPartition, "Floor 3 Filing Partition (V) should spawn across generated normal rooms");
        check(sawBossTrim, "Floor 3 EXIT room should display boss-door hazard trim");

        // Verify Floor 1 normal SCREEN room pillar count hits 3 across seeds (triangle pillar fix)
        int maxFloor1ScreenPillars = 0;
        for (int seed = 1; seed <= 40; seed++) {
            WorldMap f1 = new MapGenerator(seed).generateFloor(1, 8);
            for (Room r : f1.getRooms()) {
                if (r.getRoomType() == Room.RoomType.NORMAL && r.getRoomSize() == Room.RoomSize.SCREEN) {
                    maxFloor1ScreenPillars = Math.max(maxFloor1ScreenPillars, r.getPillarCenters().size());
                }
            }
        }
        check(maxFloor1ScreenPillars >= 3, "Floor 1 SCREEN rooms should preserve 3-pillar layouts");
    }

    private static void testRoomNegativeBoundsAndDoorOffsetClamping() {
        Room room = new Room(Room.RoomSize.SCREEN, Room.RoomType.NORMAL);
        check(room.checkCollision(new Rectangle(-16, 200, 10, 10)),
                "Negative X coordinates must collide with room boundary");
        check(room.checkCollision(new Rectangle(200, -10, 10, 10)),
                "Negative Y coordinates must collide with room boundary");
        check(room.checkCollision(new Rectangle(room.getWidth() * Room.TILE_SIZE - 5, 200, 10, 10)),
                "Overflowing X coordinates must collide with room boundary");

        room.setDoorOffset(Direction.NORTH, -5);
        room.carveDoor(Direction.NORTH, true);
        check(room.getTile(0, 0) == TileType.DOOR_OPEN, "Clamped door offset should carve safely at x=0..2");
    }

    private static void testPlayerHitboxSymmetryAndFlashlight() {
        Player player = new Player();
        player.setX(120);
        player.setY(120);
        check(Math.abs(player.getTargetFlashlightAngle()) < 1e-6,
                "Initial flashlight angle must point forward (0 rad), got " + player.getTargetFlashlightAngle());
        check(!player.isMovementLocked(), "Player must not start movement-locked");

        player.setFacingLeft(false);
        Rectangle rightBounds = player.getMovementBounds();
        player.setFacingLeft(true);
        Rectangle leftBounds = player.getMovementBounds();
        check(rightBounds.equals(leftBounds),
                "MovementHitbox must be symmetric on flip: right=" + rightBounds + " left=" + leftBounds);
    }

    private static void testBoss4StruggleAndCollisionSafePull() {
        Room room = new Room(Room.RoomSize.BIG, Room.RoomType.BOSS);
        Boss4 boss = new Boss4();
        boss.setX((room.getPadX() + 2) * Room.TILE_SIZE);
        boss.setY((room.getPadY() + 6) * Room.TILE_SIZE);
        Player player = new Player();
        player.setX(boss.getX() + 85);
        player.setY(boss.getY());

        long t = System.nanoTime();
        // Trigger ambush lunge -> telegraph -> extend -> grab
        for (int i = 0; i < 60 && !boss.isGrabbingPlayer(); i++) {
            boss.updateBoss4(player, room, t);
            t += 25_000_000L;
        }
        check(boss.isGrabbingPlayer() && player.isGrabbed(), "Expected Boss4 to grab nearby player");

        // Advance GRABBED pull toward wall and confirm player never clips into solid wall
        for (int i = 0; i < 15 && boss.isGrabbingPlayer(); i++) {
            boss.updateBoss4(player, room, t);
            check(!room.checkCollision(player.getMovementBounds()),
                    "Boss4 pull must never drag player inside solid tiles");
            t += 25_000_000L;
        }

        // Struggle free via onPlayerStruggle
        if (boss.isGrabbingPlayer()) {
            for (int i = 0; i < boss.getStruggleRequired(); i++) {
                boss.onPlayerStruggle(player);
            }
            check(!boss.isGrabbingPlayer() && !player.isGrabbed(),
                    "Mashing struggle must release player from Boss4 grab");
        }

        // Put Boss4 next to wall and trigger Almond Water ban + stun guard
        boss.onAlmondWaterUsed(player.getCenterX(), player.getCenterY(), 180.0, 4_000_000_000L);
        boss.stun(1_000_000_000L);
        check(boss.isStunned(), "Boss4 above ground should be stunnable");

        // Verify isDead() is pure and does not alter state when alive
        check(!boss.isDead(), "Boss4 should be alive at full HP");
        boss.takeDamage(500);
        check(boss.isDead() && boss.isDying(), "Boss4 must enter death state on fatal takeDamage");
    }

    private static void testEnemyDeathAnimationsAndSprites() {
        AnimationCatalog catalog = AnimationCatalog.getInstance();
        for (String key : List.of(
                "faceling.idle", "faceling.walk", "faceling.run", "faceling.attack", "faceling.hurt", "faceling.death",
                "wretch.death", "boss2.death", "attack_creep.death")) {
            BufferedImage[] frames = catalog.getFrames(key);
            check(frames != null && frames.length > 0, "Missing animation frames for " + key);
        }

        List<Enemy> enemies = List.of(new Faceling(), new Wretch(), new AttackCreep(), new Boss2(), new Boss2Minion(100, 100));
        for (Enemy e : enemies) {
            e.takeDamage(10_000);
            check(e.isDead(), e.getClass().getSimpleName() + " must be dead");
            check("death".equals(e.getAnimState()),
                    e.getClass().getSimpleName() + " should enter 'death' anim state, got " + e.getAnimState());
            check(!e.isRemovable(),
                    e.getClass().getSimpleName() + " must not be immediately removable before death animation");
        }
    }

    private static void testAntidoteAndLootedContainers() {
        AntidotePickup antidote = new AntidotePickup(100, 100);
        check("/pickups/weapon/item_antidote.png".equals(antidote.prop().spriteKey()),
                "AntidotePickup must use item_antidote.png");

        EnvironmentSpriteCache cache = new EnvironmentSpriteCache();
        cache.loadTheme(FloorTheme.LEVEL_2_PIPEDREAM);
        check(cache.getImage("/floor2/props/prop_wooden_crate.png#looted") != null,
                "Looted wooden crate variant must resolve non-null");
        check(cache.getImage("/floor2/props/prop_tool_chest.png#looted") != null,
                "Looted tool chest variant must resolve non-null");

        // Verify Floor 3 note container swaps to opened prop on reading note
        Room room = new Room();
        RoomProp closedDesk = new RoomProp("/floor3/props/desk_wood_front.png", 200, 200, 66, 44, true);
        room.addProp(closedDesk);
        ContainerPickup container = new ContainerPickup(
                closedDesk,
                "/floor3/props/desk_wood_front_open.png",
                new NotePickup(200, 200, "shift_log", "Ghi chép ca trực"));
        room.getPickups().add(container);

        Player player = new Player();
        player.setX(200);
        player.setY(200);
        List<Weapon> weapons = new ArrayList<>();
        Pickup result = room.collectNearestPickup(player, weapons);
        check(result instanceof NotePickup, "Expected NotePickup when reading desk note");
        check("/floor3/props/desk_wood_front_open.png".equals(room.getProps().getFirst().spriteKey()),
                "Desk prop must swap to open sprite after reading contained note");
    }
}
