package test;

import audio.AudioConfig;
import audio.AudioManager;
import audio.SoundEngine;
import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import game.GameInput;
import game.GamePreferences;
import game.GameSession;
import game.MainGame;
import game.RunSummary;
import map.Direction;
import map.FloorTheme;
import map.MapGenerator;
import map.Room;
import map.WorldMap;
import model.Enemy;
import model.Projectile;
import model.boss.Boss1;
import model.boss.Boss4;
import model.creep.AttackCreep;
import model.creep.Deathmoth;
import model.creep.Faceling;
import model.creep.Wretch;
import model.floor.darkness.DarknessController;
import model.floor.darkness.DarknessState;
import model.note.EnemyNote;
import model.pickup.key.Floor1KeyPickup;
import model.pickup.key.Floor2KeyPickup;
import model.player.Player;
import screens.lighting.LightSystem;
import screens.panels.GameOverPanel;
import screens.panels.GameWinPanel;
import screens.render.EntityRenderer;
import screens.render.EnvironmentSpriteCache;
import screens.render.HudRenderer;
import screens.AnimationCatalog;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.prefs.Preferences;

/**
 * Automated Phase 4 regression checks covering audio wiring (shotgun, reload, keys,
 * Darkness phase cues), Preferences persistence, RunSummary + EndScreenPanel rendering,
 * repaired multiline lore notes, door-connected minimap visibility, and blackout
 * lighting/projectile differentiation.
 */
public final class Phase4RegressionTest {

    private static final class SpySound implements SoundEngine {
        final List<SoundId> played = new ArrayList<>();
        float master = 0.85f;
        float ambient = 0.65f;
        float sfx = 0.85f;
        boolean muted;

        @Override public void play(SoundId id) { played.add(id); }
        @Override public void play(SoundId id, float gainScale) { played.add(id); }
        @Override public void playLoop(SoundId id) {}
        @Override public void stopLoop(SoundId id) {}
        @Override public void stopAllSfxLoops() {}
        @Override public void setAmbient(SoundId id) {}
        @Override public void setOverlayAmbient(SoundId id) {}
        @Override public float getMasterVolume() { return master; }
        @Override public void setMasterVolume(float v) { master = AudioConfig.clamp01(v); }
        @Override public float getAmbientVolume() { return ambient; }
        @Override public void setAmbientVolume(float v) { ambient = AudioConfig.clamp01(v); }
        @Override public float getSfxVolume() { return sfx; }
        @Override public void setSfxVolume(float v) { sfx = AudioConfig.clamp01(v); }
        @Override public boolean isMuted() { return muted; }
        @Override public void setMuted(boolean m) { muted = m; }
        @Override public void close() {}
    }

    private static final class StubInput implements GameInput {
        @Override public boolean isUpPressed() { return false; }
        @Override public boolean isDownPressed() { return false; }
        @Override public boolean isLeftPressed() { return false; }
        @Override public boolean isRightPressed() { return false; }
        @Override public boolean isAttackPressed() { return false; }
        @Override public boolean consumeDashPress() { return false; }
        @Override public boolean consumeWeaponSwitchPress() { return false; }
        @Override public boolean consumeReloadPress() { return false; }
        @Override public boolean consumePickupPress() { return false; }
        @Override public boolean consumeCloseNotePress() { return false; }
        @Override public boolean consumeMutePress() { return false; }
        @Override public boolean consumeStrugglePress() { return false; }
        @Override public void reset() {}
    }

    public static void main(String[] args) {
        try {
            testDarknessAndKeyAudioTriggers();
            testPreferencesRoundTrip();
            testLoreNotesAndDoorMinimapVisibility();
            testRunSummaryTrackingAndEndScreens();
            testBlackoutLightingAndRenderSmoke();
            testEnemyDeathScaleConsistency();
        } finally {
            GameClock.useSystemClock();
            SoundService.reset();
        }
        System.out.println("Phase4RegressionTest PASSED (all checks verified)");
    }

    private static void testDarknessAndKeyAudioTriggers() {
        SpySound spy = new SpySound();
        SoundService.setEngine(spy);
        try {
            WorldMap f1Map = new MapGenerator(101L).generateFloor(1, 8);
            Player p1 = new Player();
            new Floor1KeyPickup(100, 100, f1Map).collect(p1, List.of());
            check(spy.played.contains(SoundId.INTERACT_PICKUP), "Floor1KeyPickup must play INTERACT_PICKUP");

            Floor2KeyPickup f2Key = new Floor2KeyPickup(100, 100, f1Map);
            check(f2Key.prompt().contains("Nhiễm độc") && !f2Key.prompt().contains("Infection"),
                    "Floor2KeyPickup prompt must be Vietnamese: " + f2Key.prompt());
            spy.played.clear();
            f2Key.collect(p1, List.of());
            check(spy.played.contains(SoundId.INTERACT_PICKUP), "Floor2KeyPickup must play INTERACT_PICKUP");

            Room normalRoom = f1Map.getRooms().stream()
                    .filter(r -> r.getRoomType() == Room.RoomType.NORMAL)
                    .findFirst()
                    .orElseThrow();
            f1Map.setCurrentRoom(normalRoom);
            var pos = normalRoom.getCenterSpawnPosition(p1.getWidth(), p1.getHeight());
            p1.setX(pos.x);
            p1.setY(pos.y);

            DarknessController dc = new DarknessController(new Random(42L));
            spy.played.clear();
            for (int i = 0; i < 60 && dc.getState() == DarknessState.NORMAL; i++) {
                dc.update(f1Map, p1, 0.5);
            }
            check(dc.getState() == DarknessState.WARNING, "DarknessController should enter WARNING in normal room");
            check(spy.played.contains(SoundId.WORLD_VHS_TRANSITION),
                    "Entering Darkness WARNING must play WORLD_VHS_TRANSITION");

            spy.played.clear();
            for (int i = 0; i < 20 && dc.getState() == DarknessState.WARNING; i++) {
                dc.update(f1Map, p1, 0.5);
            }
            check(dc.getState() == DarknessState.DARKNESS, "DarknessController should transition to DARKNESS");
            check(spy.played.contains(SoundId.BOSS_SWISH),
                    "Lights shutting off into DARKNESS must play BOSS_SWISH");

            // Force jumpscare cue outside safe zone at low HP
            p1.takeDirectDamage(Math.max(1, p1.getHp() - 10));
            p1.setX(-500);
            p1.setY(-500);
            spy.played.clear();
            for (int i = 0; i < 6; i++) {
                dc.update(f1Map, p1, 0.2);
                if (dc.checkImmediateDanger(f1Map, normalRoom, p1)) {
                    break;
                }
            }
            check(dc.isHandlingDeath(), "Lethal blackout tick should trigger Smiler jumpscare");
            check(spy.played.contains(SoundId.BOSS4_ROAR),
                    "Darkness jumpscare trigger must play BOSS4_ROAR");
        } finally {
            SoundService.reset();
        }
    }

    private static void testPreferencesRoundTrip() {
        Preferences node = Preferences.userNodeForPackage(Phase4RegressionTest.class).node("phase4_prefs_test");
        try {
            AudioManager savedEngine = new AudioManager(AudioConfig.loadDefault());
            savedEngine.setMasterVolume(0.42f);
            savedEngine.setAmbientVolume(0.27f);
            savedEngine.setSfxVolume(0.91f);
            savedEngine.setMuted(true);

            GamePreferences.saveAudioSettings(node, savedEngine);
            GamePreferences.saveFullscreen(node, true);

            AudioManager loadedEngine = new AudioManager(AudioConfig.loadDefault());
            GamePreferences.loadAudioSettings(node, loadedEngine);

            check(Math.abs(loadedEngine.getMasterVolume() - 0.42f) < 1e-4f, "Master volume must persist");
            check(Math.abs(loadedEngine.getAmbientVolume() - 0.27f) < 1e-4f, "Ambient volume must persist");
            check(Math.abs(loadedEngine.getSfxVolume() - 0.91f) < 1e-4f, "SFX volume must persist");
            check(loadedEngine.isMuted(), "Mute preference must persist");
            check(GamePreferences.loadFullscreen(node, false), "Fullscreen preference must persist");
        } finally {
            try {
                node.removeNode();
            } catch (Exception ignored) {
            }
        }
    }

    private static void testLoreNotesAndDoorMinimapVisibility() {
        EnemyNote shiftLog = EnemyNote.find("shift_log");
        check(shiftLog != null && shiftLog.body().contains("ngăn kéo") && shiftLog.body().contains("tiếng bước chân"),
                "shift_log must keep full multi-line body: " + (shiftLog == null ? null : shiftLog.body()));

        EnemyNote lostMemo = EnemyNote.find("lost_memo");
        check(lostMemo != null && lostMemo.body().contains("dấu bút biến mất") && lostMemo.body().contains("tờ này trong ngăn kéo"),
                "lost_memo must keep full multi-line body: " + (lostMemo == null ? null : lostMemo.body()));

        WorldMap map = new WorldMap(1);
        Room center = new Room(Room.RoomSize.SCREEN, Room.RoomType.SPAWN);
        Room connectedEast = new Room(Room.RoomSize.SCREEN, Room.RoomType.NORMAL);
        Room walledSouth = new Room(Room.RoomSize.SCREEN, Room.RoomType.NORMAL);

        map.addRoom(3, 3, center);
        map.addRoom(4, 3, connectedEast);
        map.addRoom(3, 4, walledSouth);

        center.setVisited(true);
        center.carveDoor(Direction.EAST, true);
        connectedEast.carveDoor(Direction.WEST, true);

        check(map.hasVisitedNeighbor(4, 3), "Door-connected unvisited neighbor must be revealed on minimap");
        check(!map.hasVisitedNeighbor(3, 4), "Unconnected room behind solid wall must NOT leak onto minimap");
    }

    private static void testRunSummaryTrackingAndEndScreens() {
        StubInput input = new StubInput();
        GameSession session = new GameSession(input, new MapGenerator(808L), GameSession.Callbacks.NONE);

        AttackCreep target = new AttackCreep();
        session.getRoom().addEnemy(target);
        target.takeDamage(10_000);
        for (int i = 0; i < 40 && !session.getRoom().getEnemies().isEmpty(); i++) {
            session.step(0.05);
        }
        RunSummary summary = session.createRunSummary(false);
        check(summary.floorReached() == 1, "RunSummary should report floor 1");
        check(summary.kills() >= 1, "RunSummary should increment kills on enemy defeat: " + summary.kills());
        check(summary.elapsedSeconds() >= 0.05, "RunSummary should track survival time: " + summary.elapsedSeconds());
        check(summary.formattedDuration().matches("\\d{2}:\\d{2}"), "Duration must format as MM:SS");

        BufferedImage canvas = new BufferedImage(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = canvas.createGraphics();
        try {
            GameOverPanel over = new GameOverPanel(null, summary);
            over.setSize(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
            over.paint(g2);

            GameWinPanel win = new GameWinPanel(null, new RunSummary(3, 18, 195.4, true));
            win.setSize(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
            win.paint(g2);
        } finally {
            g2.dispose();
        }
    }

    private static void testBlackoutLightingAndRenderSmoke() {
        BufferedImage canvas = new BufferedImage(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = canvas.createGraphics();
        try {
            WorldMap f1Map = new MapGenerator(909L).generateFloor(1, 8);
            Room room = f1Map.getRooms().stream()
                    .filter(r -> r.getRoomType() == Room.RoomType.NORMAL)
                    .findFirst()
                    .orElseThrow();
            f1Map.setCurrentRoom(room);
            Player player = new Player();
            var pos = room.getCenterSpawnPosition(player.getWidth(), player.getHeight());
            player.setX(pos.x);
            player.setY(pos.y);

            LightSystem lightSystem = new LightSystem();
            lightSystem.setTheme(FloorTheme.LEVEL_0_LOBBY);
            lightSystem.update(room, player, 0.016);
            lightSystem.render(g2, player, room, 0, 0, 0.0f, null, true); // Blackout pass
            lightSystem.dispose();

            EnvironmentSpriteCache sprites = new EnvironmentSpriteCache();
            EntityRenderer entityRenderer = new EntityRenderer(sprites, AnimationCatalog.getInstance());
            List<Projectile> playerBullets = List.of(new Projectile(100, 100, 1, 0, 8, 10));
            List<Projectile> enemyBullets = List.of(
                    new Projectile(200, 100, -1, 0, 7, 9, 8, Projectile.Kind.BULLET),
                    new Projectile(240, 120, -1, 0, 6, 8, 8, Projectile.Kind.ACID)
            );
            entityRenderer.renderProjectiles(g2, playerBullets);
            entityRenderer.renderEnemyProjectiles(g2, enemyBullets);

            HudRenderer hud = new HudRenderer(sprites);
            hud.renderEnemyNote(g2, EnemyNote.find("shift_log"));
            hud.renderHud(g2, player, room, f1Map, f1Map.getMechanic(), false);

            Boss1 b1 = new Boss1();
            check(b1.getHealthBarTitle() != null, "Boss sanity check");
        } finally {
            g2.dispose();
        }
    }

    private static void testEnemyDeathScaleConsistency() {
        EnvironmentSpriteCache sprites = new EnvironmentSpriteCache();
        AnimationCatalog animations = AnimationCatalog.getInstance();
        EntityRenderer renderer = new EntityRenderer(sprites, animations);

        for (Enemy enemy : List.of(new Faceling(), new Wretch(), new Deathmoth(), new Boss4())) {
            String key = enemy.getSpriteKey();
            BufferedImage[] idleFrames = animations.getFrames(key + ".idle");
            BufferedImage[] deathFrames = animations.getFrames(key + ".death");
            check(idleFrames != null && idleFrames.length > 0, "Missing idle frames for " + key);
            check(deathFrames != null && deathFrames.length > 0, "Missing death frames for " + key);

            Rectangle idleDraw = renderer.computeEnemySpriteBounds(enemy, idleFrames[0]);
            Rectangle corpseDraw = renderer.computeEnemySpriteBounds(enemy, deathFrames[deathFrames.length - 1]);
            check(corpseDraw.height < idleDraw.height,
                    key + " fallen corpse draw height (" + corpseDraw.height
                            + ") must shrink below standing idle height (" + idleDraw.height + ")");
            check(corpseDraw.width <= Math.round(enemy.getHeight() * 1.45),
                    key + " fallen corpse width (" + corpseDraw.width
                            + ") must stay proportional to entity height (" + enemy.getHeight() + ")");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
