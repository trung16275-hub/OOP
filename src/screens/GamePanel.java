package screens;

import audio.SoundService;
import game.GameSession;
import game.MainGame;
import map.FloorTheme;
import map.Room;
import model.floor.FloorMechanic;
import model.player.Player;
import screens.input.KeyHandler;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;

/**
 * Thin Swing presentation host for {@link GameSession}, driving a fixed 60 Hz
 * update accumulator and rendering frames through {@link GameRenderer}.
 */
public class GamePanel extends JPanel implements Runnable {
    private static final long FIXED_STEP_NANOS = 16_666_667L;
    private static final long MAX_FRAME_DELTA_NANOS = 100_000_000L;
    private static final int MAX_STEPS_PER_FRAME = 5;

    private final MainGame mainFrame;
    private Thread gameThread;
    private volatile boolean isRunning;
    private final Object stateLock = new Object();

    private final KeyHandler keyH = new KeyHandler();
    private final GameRenderer renderer = new GameRenderer();
    private final GameSession session;

    public GamePanel(MainGame mainFrame) {
        setPreferredSize(new Dimension(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT));
        this.mainFrame = mainFrame;
        this.addKeyListener(keyH);
        this.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                keyH.reset();
            }
        });
        setFocusable(true);

        this.session = new GameSession(keyH, new GameSession.Callbacks() {
            @Override
            public void onThemeLoaded(FloorTheme theme, Color ambientDarkness) {
                renderer.loadTheme(theme);
                renderer.getLightSystem().setAmbientDarkness(ambientDarkness);
            }

            @Override
            public void onRoomTransitionVfx() {
                renderer.triggerRoomTransitionVfx();
            }

            @Override
            public void onClearRoomTransitionVfx() {
                renderer.clearRoomTransitionVfx();
            }

            @Override
            public void onStepVisuals(Room room, Player player, double dtSeconds) {
                renderer.updateVfx(dtSeconds);
                renderer.getLightSystem().update(room, player, dtSeconds);
            }

            @Override
            public long getPlayerDeathDurationMs(Player player) {
                return renderer.getPlayerDeathDurationMs(player);
            }

            @Override
            public void onGameOver() {
                endGame();
            }

            @Override
            public void onGameWin() {
                winGame();
            }
        });
    }

    public void initNewGame() {
        synchronized (stateLock) {
            session.initNewGame();
        }
    }

    public void startGameLoop() {
        isRunning = true;
        gameThread = new Thread(this, "GameLoop");
        gameThread.start();
    }

    @Override
    public void run() {
        long previousNanos = System.nanoTime();
        long accumulatorNanos = 0L;

        while (isRunning) {
            long frameStart = System.nanoTime();
            long frameDelta = Math.max(0L, Math.min(MAX_FRAME_DELTA_NANOS, frameStart - previousNanos));
            previousNanos = frameStart;
            accumulatorNanos += frameDelta;

            int steps = 0;
            synchronized (stateLock) {
                while (accumulatorNanos >= FIXED_STEP_NANOS && steps < MAX_STEPS_PER_FRAME && isRunning) {
                    session.step(GameSession.FIXED_STEP_SECONDS);
                    accumulatorNanos -= FIXED_STEP_NANOS;
                    steps++;
                }
                if (accumulatorNanos >= FIXED_STEP_NANOS && steps >= MAX_STEPS_PER_FRAME) {
                    accumulatorNanos = 0L;
                }
            }

            if (steps > 0) {
                repaint();
            }

            long remainingMs = (FIXED_STEP_NANOS - (System.nanoTime() - frameStart)) / 1_000_000L;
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

    private void endGame() {
        isRunning = false;
        SoundService.stopAllSfxLoops();
        SwingUtilities.invokeLater(() -> {
            if (mainFrame.getContentPane() == this) {
                mainFrame.showGameOver();
            }
        });
    }

    private void winGame() {
        isRunning = false;
        SoundService.stopAllSfxLoops();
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
            session.dispose();
            renderer.dispose();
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
            FloorMechanic mechanic = session.getWorldMap() == null
                    ? FloorMechanic.NONE
                    : session.getWorldMap().getMechanic();
            renderer.render(
                    g2,
                    session.getPlayer(),
                    session.getRoom(),
                    session.getWorldMap(),
                    session.getProjectiles(),
                    session.getPlayerDeathElapsedMs(),
                    session.getEnemyProjectiles(),
                    session.getRoomEffects(),
                    SoundService.get().isMuted()
            );
            if (!mechanic.isHandlingDeath() && session.getOpenNote() != null) {
                renderer.renderEnemyNote(g2, session.getOpenNote());
            }
        }
    }
}
