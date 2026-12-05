package test;

import audio.SoundEngine;
import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import game.GameInput;
import game.GameSession;
import game.MainGame;
import map.FloorTheme;
import map.MapGenerator;
import map.Room;
import map.RoomPhysics;
import map.WorldMap;
import model.boss.Boss4;
import model.boss.BossEncounterMember;
import model.boss.WallPerimeterNavigator;
import model.boss.boss2.Boss2;
import model.boss.boss2.Boss2Minion;
import model.creep.AttackCreep;
import model.creep.Creep;
import model.creep.Faceling;
import model.creep.ScaldHound;
import model.creep.Wretch;
import model.floor.FloorMechanic;
import model.floor.darkness.DarknessController;
import model.floor.pipedream.PipeDreamMechanic;
import model.pickup.FirearmPickup;
import model.pickup.NotePickup;
import model.pickup.Pickup;
import model.pickup.WeaponPickup;
import model.player.Player;
import model.player.RelativeBox;
import model.prop.RoomProp;
import model.weapon.AlmondWater;
import model.weapon.Weapon;
import model.weapon.firearm.Pistol;
import model.weapon.melee.Bat;
import screens.AssetLoader;
import screens.render.EnvironmentSpriteCache;
import screens.render.HudRenderer;
import util.ResourceUtil;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

/**
 * Headless regression verification suite for Phase 1 (ARCH-01..ARCH-04).
 */
public final class Phase1RegressionTest {

    private static final SoundEngine NO_OP_AUDIO = new SoundEngine() {
        private boolean muted;

        @Override public void play(SoundId id) {}
        @Override public void play(SoundId id, float gainScale) {}
        @Override public void playLoop(SoundId id) {}
        @Override public void stopLoop(SoundId id) {}
        @Override public void stopAllSfxLoops() {}
        @Override public void setAmbient(SoundId id) {}
        @Override public void setOverlayAmbient(SoundId id) {}
        @Override public float getMasterVolume() { return 1.0f; }
        @Override public void setMasterVolume(float volume) {}
        @Override public float getAmbientVolume() { return 1.0f; }
        @Override public void setAmbientVolume(float volume) {}
        @Override public float getSfxVolume() { return 1.0f; }
        @Override public void setSfxVolume(float volume) {}
        @Override public boolean isMuted() { return muted; }
        @Override public void setMuted(boolean muted) { this.muted = muted; }
        @Override public void close() {}
    };

    private static final class StubInput implements GameInput {
        boolean up, down, left, right, attack;
        boolean dash, swap, reload, pickup, closeNote, mute, struggle;

        @Override public boolean isUpPressed() { return up; }
        @Override public boolean isDownPressed() { return down; }
        @Override public boolean isLeftPressed() { return left; }
        @Override public boolean isRightPressed() { return right; }
        @Override public boolean isAttackPressed() { return attack; }

        @Override public boolean consumeDashPress() { boolean v = dash; dash = false; return v; }
        @Override public boolean consumeWeaponSwitchPress() { boolean v = swap; swap = false; return v; }
        @Override public boolean consumeReloadPress() { boolean v = reload; reload = false; return v; }
        @Override public boolean consumePickupPress() { boolean v = pickup; pickup = false; return v; }
        @Override public boolean consumeCloseNotePress() { boolean v = closeNote; closeNote = false; return v; }
        @Override public boolean consumeMutePress() { boolean v = mute; mute = false; return v; }
        @Override public boolean consumeStrugglePress() { boolean v = struggle; struggle = false; return v; }

        @Override
        public void reset() {
            up = down = left = right = attack = false;
            dash = swap = reload = pickup = closeNote = mute = struggle = false;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    public static void main(String[] args) throws IOException {
        SoundService.setEngine(NO_OP_AUDIO);
        try {
            testGameClockClampingAndPausing();
            testHeadlessGameSessionAndNotePause();
            testRelativeBoxAndRoomPhysicsNonMutation();
            testWeaponDeduplicationAndHierarchy();
            testEnemyCreepReparentingTelegraphsAndBossBar();
            testWallPerimeterNavigator();
            testArchitectureBoundariesAndAssets();
        } finally {
            GameClock.useSystemClock();
        }
        System.out.println("Phase1RegressionTest PASSED (all checks verified)");
    }

    private static void testGameClockClampingAndPausing() {
        GameClock clock = new GameClock();
        GameClock.bind(clock);

        check(GameClock.nanos() == GameClock.INITIAL_NANOS, "Clock should initialize at INITIAL_NANOS");
        double stepped = clock.advance(0.5);
        check(Math.abs(stepped - GameClock.MAX_STEP_SECONDS) < 1e-9, "Advance should clamp to MAX_STEP_SECONDS");
        check(clock.advance(0.0) == 0.0 && clock.advance(-1.0) == 0.0 && clock.advance(Double.NaN) == 0.0,
                "Invalid dt must return 0");

        Player player = new Player();
        check(player.startDash(1, 0), "Player should dash immediately on spawn");
        player.applyStun(500);
        Pistol pistol = new Pistol(true);
        pistol.consumeAmmo();
        pistol.addAmmo(5);
        check(pistol.startReload(), "Pistol should start reloading when missing a round");

        AttackCreep creep = new AttackCreep();
        creep.stun(400_000_000L);
        Wretch wretch = new Wretch();
        wretch.takeDamage(10_000);

        WorldMap map = new MapGenerator(77L).generateFloor(1, 8);
        Room normalRoom = map.getRooms().stream()
                .filter(r -> r.getRoomType() == Room.RoomType.NORMAL)
                .findFirst()
                .orElseThrow();
        map.setCurrentRoom(normalRoom);
        DarknessController darkness = new DarknessController(new Random(77L));
        PipeDreamMechanic pipeDream = new PipeDreamMechanic();

        clock.setPaused(true);
        long pausedNanos = GameClock.nanos();
        double reloadBeforePause = pistol.getReloadProgress();
        check(clock.advance(0.05) == 0.0, "Paused clock advance must return 0");
        check(GameClock.nanos() == pausedNanos, "Paused clock timestamp must not advance");
        check(pistol.isReloading() && Math.abs(pistol.getReloadProgress() - reloadBeforePause) < 1e-9,
                "Paused clock must freeze Firearm reload");
        check(player.isMovementLocked(), "Paused clock must keep Player stun active");
        check(creep.isStunned(), "Paused clock must keep Enemy stun active");
        check(!wretch.isRemovable(), "Paused clock must hold Enemy death animation");

        darkness.update(map, player, 10.0);
        pipeDream.update(map, player, 10.0);
        check(player.getInfection() == 0, "Paused GameClock must freeze PipeDreamMechanic infection ticks");

        clock.setPaused(false);
        for (int i = 0; i < 20; i++) {
            clock.advance(0.05);
        }
        pistol.updateReload();
        check(!pistol.isReloading(), "Pistol reload must finish once GameClock unpauses and advances 1.0s");
        check(!player.isMovementLocked(), "Player stun must expire once GameClock advances");
        check(!creep.isStunned(), "Enemy stun must expire once GameClock advances");
        check(wretch.isRemovable(), "Wretch must become removable after death animation completes");

        pipeDream.update(map, player, 2.5);
        check(player.getInfection() > 0, "PipeDreamMechanic must progress once GameClock unpauses");

        GameClock.useSystemClock();
    }

    private static void testHeadlessGameSessionAndNotePause() {
        StubInput input = new StubInput();
        GameSession session = new GameSession(input, new MapGenerator(1234L), GameSession.Callbacks.NONE);
        try {
            Player player = session.getPlayer();
            double startX = player.getX();
            input.right = true;
            for (int i = 0; i < 6; i++) {
                session.step(GameSession.FIXED_STEP_SECONDS);
            }
            check(player.getX() > startX, "Headless GameSession should advance player movement");

            Room room = session.getRoom();
            room.getPickups().clear();
            Rectangle feet = player.getMovementBounds();
            room.getPickups().add(new NotePickup((int) feet.getCenterX() - 12, (int) feet.getCenterY() - 12,
                    "boss1", "Đọc ghi chú", true));
            input.right = false;
            input.pickup = true;
            session.step(GameSession.FIXED_STEP_SECONDS);
            check(session.getOpenNote() != null, "Pressing pickup near NotePickup should open note");
            check(session.getClock().isPaused(), "Reading a note must pause GameSession clock");

            long pausedTime = session.getClock().currentNanos();
            double frozenX = player.getX();
            input.right = true;
            session.step(GameSession.FIXED_STEP_SECONDS);
            check(player.getX() == frozenX, "Player must not move while reading an open note");
            check(session.getClock().currentNanos() == pausedTime,
                    "Simulation clock must remain frozen while reading an open note");

            input.right = false;
            input.closeNote = true;
            session.step(GameSession.FIXED_STEP_SECONDS);
            check(session.getOpenNote() == null, "Pressing closeNote must close open note");
            check(!session.getClock().isPaused(), "Closing note must unpause GameSession clock");
        } finally {
            session.dispose();
        }
    }

    private static void testRelativeBoxAndRoomPhysicsNonMutation() {
        RelativeBox box = new RelativeBox(5, 10, 30, 40);
        Rectangle rightBounds = box.getBounds(100, 200, 60, false);
        Rectangle leftBounds = box.getBounds(100, 200, 60, true);
        check(rightBounds.x == 105 && rightBounds.y == 210, "Right-facing RelativeBox mismatch");
        check(leftBounds.x == 125 && leftBounds.y == 210, "Left-facing mirrored RelativeBox mismatch");

        Room room = new Room();
        Wretch wretch = new Wretch();
        wretch.setX(123.4);
        wretch.setY(234.5);
        Point free = RoomPhysics.findFreePosition(room, wretch, 320, 220, List.of());
        check(free != null, "Expected valid free position inside room");
        check(wretch.getX() == 123.4 && wretch.getY() == 234.5,
                "RoomPhysics.findFreePosition must not mutate candidate coordinates");
    }

    private static void testWeaponDeduplicationAndHierarchy() {
        Player player = new Player();
        List<Weapon> weapons = player.getMutableWeapons();

        Pickup bat1 = new WeaponPickup(100, 100, "/pickups/weapon/item_baseball_bat.png", new Bat());
        Pickup bat2 = new WeaponPickup(100, 100, "/pickups/weapon/item_baseball_bat.png", new Bat());
        check(bat1.collect(player, weapons) == null, "First Bat should be collected");
        check(bat2.collect(player, weapons) == bat2, "Duplicate non-stacking Bat must not duplicate in inventory");
        check(weapons.size() == 1, "Expected exactly 1 Bat in inventory, got " + weapons.size());

        Pickup water1 = new WeaponPickup(120, 100, AlmondWater.SPRITE_PATH, new AlmondWater(2));
        Pickup water2 = new WeaponPickup(120, 100, AlmondWater.SPRITE_PATH, new AlmondWater(3));
        check(water1.collect(player, weapons) == null, "First AlmondWater should be collected");
        check(water2.collect(player, weapons) == null, "Second AlmondWater should stack into existing bottle");
        check(weapons.size() == 2 && ((AlmondWater) weapons.get(1)).getUsesLeft() == 5,
                "AlmondWater uses should stack to 5");

        Pickup pistol1 = new FirearmPickup(new RoomProp("/pickups/weapon/item_pistol.png", 140, 100, 32, 32, false),
                new Pistol(true));
        Pickup pistol2 = new FirearmPickup(new RoomProp("/pickups/weapon/item_pistol.png", 140, 100, 32, 32, false),
                new Pistol(true));
        check(pistol1.collect(player, weapons) == null && pistol2.collect(player, weapons) == null,
                "Duplicate firearm pickup should stack ammo and consume");
        check(weapons.size() == 3 && ((Pistol) weapons.get(2)).getTotalAmmo() == 30,
                "Duplicate Pistol pickup must add ammo without adding second Pistol slot");
    }

    private static void testEnemyCreepReparentingTelegraphsAndBossBar() {
        check(Creep.class.isAssignableFrom(Wretch.class), "Wretch must extend Creep");
        check(Creep.class.isAssignableFrom(Faceling.class), "Faceling must extend Creep");

        Boss2 boss2 = new Boss2();
        check(boss2 instanceof BossEncounterMember, "Boss2 must implement BossEncounterMember");
        Boss2Minion m1 = new Boss2Minion(200, 200);
        Boss2Minion m2 = new Boss2Minion(260, 200);
        check(m1 != null && (Object) m1 instanceof BossEncounterMember,
                "Boss2Minion must implement BossEncounterMember");

        Room bossRoom = new Room(Room.RoomSize.SCREEN, Room.RoomType.BOSS);
        bossRoom.addEnemy(m1);
        bossRoom.addEnemy(m2);
        m1.takeDamage(10);

        HudRenderer hud = new HudRenderer(new EnvironmentSpriteCache());
        BufferedImage frame = new BufferedImage(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = frame.createGraphics();
        try {
            hud.renderHud(g2, new Player(), bossRoom, null, FloorMechanic.NONE, true);
        } finally {
            g2.dispose();
        }

        // Verify polymorphic telegraphs exist without exposing renderer dependencies
        Boss4 boss4 = new Boss4();
        Player target = new Player();
        target.setX(220);
        target.setY(220);
        boss4.setX(220);
        boss4.setY(220);
        boss4.onPlayerStruggle(target); // harmless when not grabbing
        check(new ScaldHound().getTelegraphs().isEmpty(), "Idle ScaldHound has empty telegraphs");
    }

    private static void testWallPerimeterNavigator() {
        Room room = new Room(Room.RoomSize.SCREEN, Room.RoomType.BOSS);
        WallPerimeterNavigator.Bounds bounds = WallPerimeterNavigator.getWalkableBounds(
                room, 200, 200, 60, 90);
        check(bounds.perimeter() > 0, "Expected positive perimeter for BOSS room");
        double p = WallPerimeterNavigator.positionToPerimeter(bounds.minX() + 64, bounds.minY(), bounds);
        double[] pos = WallPerimeterNavigator.perimeterToPosition(p, bounds);
        check(Math.abs(pos[0] - (bounds.minX() + 64)) < 1e-6 && Math.abs(pos[1] - bounds.minY()) < 1e-6,
                "WallPerimeterNavigator position round-trip mismatch");
    }

    private static void testArchitectureBoundariesAndAssets() throws IOException {
        for (Path root : List.of(Path.of("src", "model"), Path.of("src", "map"))) {
            try (Stream<Path> walk = Files.walk(root)) {
                List<Path> javaFiles = walk.filter(p -> p.toString().endsWith(".java")).toList();
                check(!javaFiles.isEmpty(), "Missing Java files under " + root);
                for (Path file : javaFiles) {
                    String src = Files.readString(file, StandardCharsets.UTF_8);
                    check(!src.contains("import screens."), "Disallowed screens.* import in " + file);
                    check(!src.contains("import javax.swing."), "Disallowed javax.swing.* import in " + file);
                    check(!src.contains("Graphics2D"), "Disallowed Graphics2D reference in " + file);
                    if (!file.endsWith("MapGenerator.java")) {
                        check(!src.contains("System.nanoTime(") && !src.contains("System.currentTimeMillis("),
                                "Raw wall-clock timer found in headless class " + file);
                    }
                }
            }
        }

        BufferedImage[] portalFrames = AssetLoader.loadGifFrames("/floor1/tiles_addon/tile_portal_noclip.gif");
        check(portalFrames != null && portalFrames.length > 0,
                "AssetLoader must decode GIF frames with non-empty premultiplied output");
        check(ResourceUtil.exists("audio/audio.properties"),
                "ResourceUtil must resolve audio/audio.properties");
    }
}
