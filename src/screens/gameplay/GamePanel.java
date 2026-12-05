package screens.gameplay;

import audio.SoundId;
import audio.SoundService;
import game.MainGame;
import map.Room;
import map.WorldMap;
import model.floor.FloorMechanic;
import model.combatant.player.Player;
import screens.input.KeyHandler;
import screens.render.GameRenderer;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.concurrent.TimeUnit;

public class GamePanel extends JPanel implements Runnable {
    private static final long FRAME_INTERVAL_NANOS = 16_666_667L;
    private static final double VISUAL_STEP_SECONDS = 0.016;

    private final MainGame mainFrame;
    private final Object stateLock = new Object();
    private final KeyHandler input = new KeyHandler();
    private final PlayerController playerController = new PlayerController(input);
    private final CombatController combatController = new CombatController();
    private final RoomController roomController = new RoomController();
    private final GameRenderer renderer = new GameRenderer();

    private volatile boolean isRunning;
    private long lastUpdateNanos;
    private long playerDeathStartNanos;

    public GamePanel(MainGame mainFrame) {
        this.mainFrame = mainFrame;
        setPreferredSize(new Dimension(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT));
        addKeyListener(input);
        setFocusable(true);
        initNewGame();
    }

    public void initNewGame() {
        synchronized (stateLock) {
            lastUpdateNanos = 0;
            playerDeathStartNanos = 0;
            SoundService.stopAllSfxLoops();
            combatController.clearRoomCombat(playerController.getPlayer());
            renderer.clearRoomTransitionVfx();
            roomController.resetFloor();
            playerController.reset();
            createFloor();
        }
    }

    public void startGameLoop() {
        isRunning = true;
        new Thread(this).start();
    }

    @Override
    public void run() {
        while (isRunning) {
            long frameStart = System.nanoTime();
            update();
            repaint();

            long remainingMs = (FRAME_INTERVAL_NANOS - (System.nanoTime() - frameStart)) / 1_000_000L;
            if (remainingMs > 0) {
                try {
                    Thread.sleep(remainingMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    private void update() {
        synchronized (stateLock) {
            long now = System.nanoTime();
            double seconds = lastUpdateNanos == 0 ? 0 : (now - lastUpdateNanos) / 1_000_000_000.0;
            lastUpdateNanos = now;

            Player player = playerController.getPlayer();
            WorldMap worldMap = roomController.getWorldMap();
            FloorMechanic mechanic = worldMap.getMechanic();
            if (mechanic.isHandlingDeath()) {
                if (mechanic.advanceDeathHandling(seconds)) endGame();
                return;
            }
            if (input.consumeMutePress() && !SoundService.get().toggleMute()) {
                SoundService.play(SoundId.UI_CLICK);
            }
            boolean closeNote = input.consumeCloseNotePress();
            if (!player.isDead()) {
                mechanic.update(worldMap, player, seconds);
                if (playerController.getOpenNote() != null && mechanic.shouldInterruptNote()) {
                    playerController.interruptNote();
                }
                if (player.isDead()) {
                    playerController.clearNote();
                }
                if (stopForFloorDanger(player)) {
                    playerController.clearNote();
                    return;
                }
            }
            if (playerController.updateOpenNote(closeNote)) return;

            renderer.updateVfx(VISUAL_STEP_SECONDS);
            if (!player.isDead()) {
                updateState();
                if (mechanic.isHandlingDeath()) return;
            }
            if (player.isDead()) {
                SoundService.stopAllSfxLoops();
                if (playerDeathStartNanos == 0) {
                    playerDeathStartNanos = System.nanoTime();
                }
                if (getPlayerDeathElapsedMs() >= renderer.getPlayerDeathDurationMs(player)) {
                    endGame();
                }
            }
        }
    }

    private boolean stopForFloorDanger(Player player) {
        WorldMap worldMap = roomController.getWorldMap();
        if (!worldMap.getMechanic().checkImmediateDanger(worldMap, roomController.getRoom(), player)) {
            return false;
        }
        SoundService.stopAllSfxLoops();
        return true;
    }

    private long getPlayerDeathElapsedMs() {
        return playerDeathStartNanos == 0 ? 0
                : TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - playerDeathStartNanos);
    }

    private void updateState() {
        Player player = playerController.getPlayer();
        WorldMap worldMap = roomController.getWorldMap();
        Room room = roomController.getRoom();
        room.resolveCombatantOverlaps();

        playerController.updateWeapons();
        double previousX = player.getX();
        double previousY = player.getY();
        playerController.move(room);
        if (stopForFloorDanger(player) || playerController.interact(worldMap, room)) return;
        playerController.updateMovementState(previousX, previousY);

        playerController.updateAttack(room, combatController::addPlayerProjectile);
        combatController.updatePlayerProjectiles(room);

        if (roomController.tryChangeRoom(player, previousX, previousY)) {
            combatController.clearRoomCombat(player);
            roomController.notifyRoomEntered(player);
            renderer.triggerRoomTransitionVfx();
            SoundService.play(SoundId.WORLD_VHS_TRANSITION);
            roomController.updateRoomAmbientOverlay();
            room = roomController.getRoom();
        }

        if (!combatController.updateEnemiesAndEffects(worldMap, room, player) || stopForFloorDanger(player)) {
            return;
        }

        roomController.updateClearState();
        if (roomController.isPlayerOnPortal(player)) {
            SoundService.play(SoundId.WORLD_PORTAL_WARP);
            if (!roomController.advanceFloor()) {
                winGame();
                return;
            }
            playerController.prepareForFloorChange();
            createFloor();
            renderer.triggerRoomTransitionVfx();
        }
        renderer.updateLighting(roomController.getRoom(), player, VISUAL_STEP_SECONDS);
    }

    private void createFloor() {
        Player player = playerController.getPlayer();
        roomController.exitFloor(player);
        combatController.clearRoomCombat(player);
        roomController.generateFloor(player);
        renderer.loadTheme(roomController.getWorldMap().getTheme());
        roomController.updateFloorAmbient();
        roomController.updateRoomAmbientOverlay();
        roomController.placePlayerInSpawnRoom(player, playerController.getWeapons());
    }

    private void endGame() {
        isRunning = false;
        SoundService.stopAllSfxLoops();
        // Swing screen changes must run on the event dispatch thread.
        SwingUtilities.invokeLater(() -> {
            if (mainFrame.getContentPane() == this) {
                mainFrame.showGameOver();
            }
        });
    }

    private void winGame() {
        isRunning = false;
        SoundService.stopAllSfxLoops();
        // Swing screen changes must run on the event dispatch thread.
        SwingUtilities.invokeLater(() -> {
            if (mainFrame.getContentPane() == this) {
                mainFrame.showGameWin();
            }
        });
    }

    @Override
    public void removeNotify() {
        if (mainFrame == null || !mainFrame.isTogglingFullscreen()) {
            isRunning = false;
            SoundService.stopAllSfxLoops();
        }
        super.removeNotify();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int panelW = getWidth();
        int panelH = getHeight();
        if (panelW <= 0 || panelH <= 0) {
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            if (panelW != MainGame.WINDOW_WIDTH || panelH != MainGame.WINDOW_HEIGHT) {
                g2.setColor(Color.BLACK);
                g2.fillRect(0, 0, panelW, panelH);

                double scale = Math.min(
                        (double) panelW / MainGame.WINDOW_WIDTH,
                        (double) panelH / MainGame.WINDOW_HEIGHT
                );
                double offsetX = (panelW - MainGame.WINDOW_WIDTH * scale) / 2.0;
                double offsetY = (panelH - MainGame.WINDOW_HEIGHT * scale) / 2.0;

                g2.translate(offsetX, offsetY);
                g2.scale(scale, scale);
                g2.clipRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            }
            renderFrame(g2);
        } finally {
            g2.dispose();
        }
    }

    private void renderFrame(Graphics2D g2) {
        synchronized (stateLock) {
            renderer.render(g2, new GameRenderer.Frame(
                    playerController.getPlayer(), roomController.getRoom(), roomController.getWorldMap(),
                    combatController.getProjectiles(), combatController.getEnemyProjectiles(),
                    combatController.getRoomEffects(), getPlayerDeathElapsedMs(), playerController.getWeaponSlots(),
                    playerController.getAlmondWaterCount(), playerController.getOpenNote(), SoundService.get().isMuted()
            ));
        }
    }
}
