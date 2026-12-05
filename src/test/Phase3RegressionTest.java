package test;

import game.GameClock;
import game.GameInput;
import game.GameSession;
import game.MainGame;
import map.FloorTheme;
import map.MapGenerator;
import map.Room;
import map.WorldMap;
import model.CombatTelegraph;
import model.boss.Boss1;
import model.boss.Boss4;
import model.floor.experiment.ExperimentController;
import model.pickup.LiquidPain;
import model.pickup.NotePickup;
import model.player.Player;
import screens.GameRenderer;
import screens.input.KeyHandler;
import screens.panels.GameOverPanel;
import screens.panels.GameWinPanel;
import screens.panels.IntroPanel;
import screens.panels.PauseOverlay;
import screens.panels.UiMenuWidgets;
import screens.render.EnvironmentSpriteCache;
import screens.render.HudRenderer;

import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.swing.JLabel;

/**
 * Automated Phase 3 regression checks covering in-game ESC pause state & clock freeze,
 * key auto-repeat debouncing, floor entry banners & callbacks, Vietnamese localization
 * across menus/HUD/bosses/mechanics, and headless rendering smoke tests.
 */
public final class Phase3RegressionTest {

    private static final class StubInput implements GameInput {
        boolean up, down, left, right, attack;
        boolean dash, weaponSwitch, reload, pickup, closeNote, mute, struggle;
        int weaponSlot = -1;

        @Override public boolean isUpPressed() { return up; }
        @Override public boolean isDownPressed() { return down; }
        @Override public boolean isLeftPressed() { return left; }
        @Override public boolean isRightPressed() { return right; }
        @Override public boolean isAttackPressed() { return attack; }

        @Override public boolean consumeDashPress() { boolean v = dash; dash = false; return v; }
        @Override public boolean consumeWeaponSwitchPress() { boolean v = weaponSwitch; weaponSwitch = false; return v; }
        @Override public int consumeWeaponSlotPress() { int s = weaponSlot; weaponSlot = -1; return s; }
        @Override public boolean consumeReloadPress() { boolean v = reload; reload = false; return v; }
        @Override public boolean consumePickupPress() { boolean v = pickup; pickup = false; return v; }
        @Override public boolean consumeCloseNotePress() { boolean v = closeNote; closeNote = false; return v; }
        @Override public boolean consumeMutePress() { boolean v = mute; mute = false; return v; }
        @Override public boolean consumeStrugglePress() { boolean v = struggle; struggle = false; return v; }

        @Override
        public void reset() {
            up = down = left = right = attack = false;
            dash = weaponSwitch = reload = pickup = closeNote = mute = struggle = false;
            weaponSlot = -1;
        }
    }

    public static void main(String[] args) {
        try {
            testEscapePauseAndClockFreeze();
            testEscapeKeyDebouncing();
            testFloorEntryCallbacksAndVietnameseText();
            testHeadlessUiAndRendererSmoke();
        } finally {
            GameClock.useSystemClock();
        }
        System.out.println("Phase3RegressionTest PASSED (all checks verified)");
    }

    private static void testEscapePauseAndClockFreeze() {
        StubInput input = new StubInput();
        List<String> enteredFloors = new ArrayList<>();
        GameSession session = new GameSession(input, new MapGenerator(303L), new GameSession.Callbacks() {
            @Override
            public void onFloorEntered(FloorTheme theme, int floorLevel) {
                enteredFloors.add(floorLevel + ":" + theme.getFloorName());
            }
        });

        check(enteredFloors.size() == 1 && enteredFloors.get(0).equals("1:Tầng 1: Tiền Sảnh"),
                "New game should notify Floor 1 Vietnamese banner on start");
        check(!session.isPaused(), "New game must start unpaused");

        session.step(0.016);
        long clockBeforePause = session.getClock().nanos();
        check(clockBeforePause > GameClock.INITIAL_NANOS, "Simulation clock should advance while unpaused");

        // Trigger ESC to pause
        input.closeNote = true;
        session.step(0.016);
        check(session.isPaused(), "Pressing ESC without open note should pause session");
        check(session.getClock().isPaused(), "GameClock must be paused while session is paused");
        long pausedNanos = session.getClock().nanos();

        // Queue gameplay actions while paused — clock and weapon slot must stay untouched
        int initialWeaponIdx = session.getPlayer().getWeapons().indexOf(session.getPlayer().getCurrentWeapon());
        input.weaponSlot = 2;
        input.dash = true;
        input.up = true;
        session.step(0.05);
        session.step(0.05);
        check(session.getClock().nanos() == pausedNanos, "Clock must remain frozen across steps while paused");
        int currentWeaponIdx = session.getPlayer().getWeapons().indexOf(session.getPlayer().getCurrentWeapon());
        check(currentWeaponIdx == initialWeaponIdx, "Paused steps must drain and ignore weapon hotkeys");

        // Trigger ESC again to resume
        input.closeNote = true;
        session.step(0.016);
        check(!session.isPaused(), "Pressing ESC while paused should resume session");
        check(!session.getClock().isPaused(), "GameClock should unpause on resume");
        session.step(0.016);
        check(session.getClock().nanos() > pausedNanos, "Clock should resume advancing after unpausing");

        // Open a nearby note and verify ESC closes the note first rather than pausing immediately
        NotePickup notePickup = session.getRoom().getPickups().stream()
                .filter(p -> p instanceof NotePickup)
                .map(p -> (NotePickup) p)
                .findFirst()
                .orElseGet(() -> {
                    NotePickup created = new NotePickup(
                            (int) session.getPlayer().getX(),
                            (int) session.getPlayer().getY(),
                            "boss1",
                            "Đọc hồ sơ Boss 1");
                    session.getRoom().getPickups().add(created);
                    return created;
                });
        session.getPlayer().setX(notePickup.prop().x());
        session.getPlayer().setY(notePickup.prop().y());
        input.pickup = true;
        session.step(0.016);
        check(session.getOpenNote() != null && !session.isPaused(), "Interacting with note opens note modal");
        input.closeNote = true;
        session.step(0.016);
        check(session.getOpenNote() == null && !session.isPaused(),
                "Pressing ESC on an open note should close the note cleanly without also toggling pause");
    }

    private static void testEscapeKeyDebouncing() {
        KeyHandler keyH = new KeyHandler();
        JLabel dummySource = new JLabel();
        KeyEvent escPress = new KeyEvent(dummySource, KeyEvent.KEY_PRESSED, 0L, 0, KeyEvent.VK_ESCAPE, (char) 27);
        KeyEvent escRelease = new KeyEvent(dummySource, KeyEvent.KEY_RELEASED, 10L, 0, KeyEvent.VK_ESCAPE, (char) 27);

        keyH.keyPressed(escPress);
        keyH.keyPressed(escPress); // simulated key repeat
        check(keyH.consumeCloseNotePress(), "First ESC press must set edge trigger");
        check(!keyH.consumeCloseNotePress(), "Auto-repeated ESC while held must not re-trigger");

        keyH.keyReleased(escRelease);
        keyH.keyPressed(escPress);
        check(keyH.consumeCloseNotePress(), "Fresh ESC press after release must trigger again");
    }

    private static void testFloorEntryCallbacksAndVietnameseText() {
        checkCleanVietnamese(FloorTheme.LEVEL_0_LOBBY.getFloorName(), "Tầng 1");
        checkCleanVietnamese(FloorTheme.LEVEL_2_PIPEDREAM.getFloorName(), "Tầng 2");
        checkCleanVietnamese(FloorTheme.LEVEL_3_OFFICE.getFloorName(), "Tầng 3");

        Boss1 boss1 = new Boss1();
        boss1.takeDamage(boss1.getMaxHp() / 2 + 10);
        check(boss1.getHealthBarTitle().contains("[CUỒNG NỘ]"),
                "Enraged Boss1 title must be localized to Vietnamese: " + boss1.getHealthBarTitle());
        check(!boss1.getHealthBarTitle().contains("ENRAGED"),
                "Enraged Boss1 title must not retain English [ENRAGED]");

        WorldMap f3Map = new MapGenerator(404L).generateFloor(3, 8);
        Room exitRoom = f3Map.getRooms().stream()
                .filter(r -> r.getRoomType() == Room.RoomType.EXIT)
                .findFirst()
                .orElseThrow();
        var exitHud = f3Map.getMechanic().getProgressHudView(exitRoom);
        check(exitHud != null && !exitHud.roomBanner().contains("ACCESS") && !exitHud.roomBanner().contains("Specimen"),
                "Floor 3 HUD banners must be Vietnamese");
        if (f3Map.getMechanic() instanceof ExperimentController exp) {
            boolean foundSpecimenBanner = f3Map.getRooms().stream()
                    .map(r -> exp.getProgressHudView(r).roomBanner())
                    .anyMatch(b -> "Phòng vật mẫu".equals(b));
            check(foundSpecimenBanner, "Floor 3 specimen room banner must be localized to Phòng vật mẫu");
        }

        for (String[] row : UiMenuWidgets.CONTROL_ROWS) {
            checkCleanVietnamese(row[0], row[0]);
            checkCleanVietnamese(row[1], row[1]);
        }
        check(UiMenuWidgets.fullscreenButtonText(true).contains("TOÀN MÀN HÌNH"), "Fullscreen text must be Vietnamese");
        check(UiMenuWidgets.muteButtonText(true).contains("ĐANG TẮT"), "Mute text must be Vietnamese");

        // Verify portal transition fires Floor 2 onFloorEntered callback
        StubInput input = new StubInput();
        List<FloorTheme> themesEntered = new ArrayList<>();
        GameSession portalSession = new GameSession(input, new MapGenerator(505L), new GameSession.Callbacks() {
            @Override
            public void onFloorEntered(FloorTheme theme, int floorLevel) {
                themesEntered.add(theme);
            }
        });
        Room activeRoom = portalSession.getRoom();
        activeRoom.getEnemies().clear();
        activeRoom.spawnPortal();
        portalSession.getWorldMap().setFloorCleared(true);
        int centerPx = (activeRoom.getWidth() / 2) * Room.TILE_SIZE;
        int centerPy = (activeRoom.getHeight() / 2) * Room.TILE_SIZE;
        portalSession.getPlayer().setX(centerPx);
        portalSession.getPlayer().setY(centerPy);
        portalSession.step(0.016);
        check(themesEntered.size() >= 2 && themesEntered.get(themesEntered.size() - 1) == FloorTheme.LEVEL_2_PIPEDREAM,
                "Entering Floor 1 exit portal must advance floor and notify Floor 2 theme");
    }

    private static void testHeadlessUiAndRendererSmoke() {
        BufferedImage canvas = new BufferedImage(
                MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = canvas.createGraphics();
        try {
            StubInput input = new StubInput();
            GameSession session = new GameSession(input, new MapGenerator(606L), GameSession.Callbacks.NONE);
            Player player = session.getPlayer();
            player.getMovementEffects().applyBuff(
                    LiquidPain.DISPLAY_NAME, LiquidPain.SPEED_MULTIPLIER, 1.35, TimeUnit.SECONDS.toNanos(10));
            player.takeDirectDamage(Math.max(1, player.getHp() - 15)); // low HP <= 25 + hurt flash active

            Room room = session.getRoom();
            Boss4 boss4 = new Boss4();
            boss4.setX(200);
            boss4.setY(200);
            boss4.takeDamage(boss4.getMaxHp() / 2);
            room.getEnemies().add(boss4);

            GameRenderer renderer = new GameRenderer();
            renderer.loadTheme(FloorTheme.LEVEL_2_PIPEDREAM);
            renderer.showFloorBanner(FloorTheme.LEVEL_2_PIPEDREAM, 2);
            renderer.updateVfx(0.4);
            renderer.render(g2, player, room, session.getWorldMap(),
                    session.getProjectiles(), 0L, session.getEnemyProjectiles(), session.getRoomEffects(), true);

            HudRenderer hud = new HudRenderer(new EnvironmentSpriteCache());
            hud.renderFloorBanner(g2, FloorTheme.LEVEL_0_LOBBY, 1, 2.0);
            hud.renderHud(g2, player, room, session.getWorldMap(),
                    session.getWorldMap().getMechanic(), true);
            renderer.dispose();

            PauseOverlay pauseOverlay = new PauseOverlay(null, session, () -> {}, () -> {});
            pauseOverlay.handleKeyPressed(KeyEvent.VK_DOWN);
            pauseOverlay.handleKeyPressed(KeyEvent.VK_DOWN);
            pauseOverlay.handleKeyPressed(KeyEvent.VK_RIGHT);
            pauseOverlay.handleKeyPressed(KeyEvent.VK_UP);
            pauseOverlay.render(g2);

            IntroPanel intro = new IntroPanel(null);
            intro.setSize(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
            intro.openOptions();
            intro.paint(g2);

            GameOverPanel over = new GameOverPanel(null);
            over.setSize(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
            over.paint(g2);

            GameWinPanel win = new GameWinPanel(null);
            win.setSize(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
            win.paint(g2);

            check(new CombatTelegraph.GrabStruggle(2, 5).progress() == 2, "Telegraph sanity check");
        } finally {
            g2.dispose();
        }
    }

    private static void checkCleanVietnamese(String text, String context) {
        check(text != null && !text.isBlank(), "Missing UI text for " + context);
        check(!text.contains("?"), "Mojibake '?' detected in " + context + ": " + text);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
