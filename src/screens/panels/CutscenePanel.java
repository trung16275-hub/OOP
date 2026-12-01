package screens.panels;

import game.MainGame;
import screens.AssetLoader;
import story.CutsceneLine;
import story.CutscenePlayer;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Full-screen visual-novel cutscene screen displaying backgrounds, speaker portraits,
 * typewriter dialogue, and skip/advance controls.
 */
public class CutscenePanel extends JPanel {
    private static final int TICK_MS = 16;
    private static final double TICK_SECONDS = TICK_MS / 1000.0;

    private static final Color BOX_TOP = new Color(18, 16, 11, 232);
    private static final Color BOX_BOTTOM = new Color(8, 7, 5, 244);
    private static final Color BORDER_OUTER = new Color(78, 54, 38);
    private static final Color BORDER_INNER = new Color(214, 174, 122);
    private static final Color SPEAKER_TAB_FILL = new Color(34, 28, 19, 245);
    private static final Color SPEAKER_TEXT = new Color(255, 226, 135);
    private static final Color BODY_TEXT = new Color(235, 229, 212);
    private static final Color MUTED_TEXT = new Color(172, 162, 138);
    private static final Color SKIP_FILL = new Color(24, 20, 14, 210);
    private static final Color SKIP_FILL_HOVER = new Color(56, 44, 29, 235);

    private static final Rectangle SKIP_BUTTON_BOUNDS = new Rectangle(MainGame.WINDOW_WIDTH - 156, 20, 132, 32);

    private final MainGame mainFrame;
    private final String title;
    private final CutscenePlayer player;
    private final Runnable onComplete;
    private final Map<String, BufferedImage> imageCache = new HashMap<>();
    private final Timer timer;

    private boolean completed;
    private boolean skipHovered;
    private double elapsedSeconds;

    /**
     * Creates a full-screen cutscene panel.
     *
     * @param mainFrame  parent window (nullable for standalone usage/tests)
     * @param title      header label shown at top-left (for example {@code "PROLOGUE"})
     * @param lines      ordered cutscene slides
     * @param onComplete callback invoked once when the cutscene finishes or is skipped
     */
    public CutscenePanel(MainGame mainFrame, String title, List<CutsceneLine> lines, Runnable onComplete) {
        this.mainFrame = mainFrame;
        this.title = title == null ? "" : title;
        this.player = new CutscenePlayer(lines);
        this.onComplete = onComplete;

        setPreferredSize(new Dimension(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT));
        setBackground(Color.BLACK);
        setFocusable(true);
        setLayout(null);

        installMouseListeners();
        installKeyBindings();

        this.timer = new Timer(TICK_MS, e -> onTick());
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if (player.isFinished()) {
            SwingUtilities.invokeLater(this::finishCutscene);
        } else if (!timer.isRunning()) {
            timer.start();
        }
    }

    @Override
    public void removeNotify() {
        if (mainFrame == null || !mainFrame.isTogglingFullscreen()) {
            timer.stop();
        }
        super.removeNotify();
    }

    private void onTick() {
        elapsedSeconds += TICK_SECONDS;
        player.update(TICK_SECONDS);
        if (player.isFinished()) {
            finishCutscene();
            return;
        }
        repaint();
    }

    private void advanceOrComplete() {
        player.advance();
        if (player.isFinished()) {
            finishCutscene();
        } else {
            repaint();
        }
    }

    private void skipCutscene() {
        player.skip();
        finishCutscene();
    }

    private void finishCutscene() {
        if (completed) {
            return;
        }
        completed = true;
        timer.stop();
        if (onComplete != null) {
            onComplete.run();
        }
    }

    private void installMouseListeners() {
        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                updateSkipHover(e.getPoint());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (skipHovered) {
                    skipHovered = false;
                    setCursor(Cursor.getDefaultCursor());
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                Point virtual = toVirtualPoint(e.getPoint());
                if (virtual != null && SKIP_BUTTON_BOUNDS.contains(virtual)) {
                    skipCutscene();
                } else {
                    advanceOrComplete();
                }
            }
        };
        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
    }

    private void updateSkipHover(Point panelPoint) {
        Point virtual = toVirtualPoint(panelPoint);
        boolean nextHover = virtual != null && SKIP_BUTTON_BOUNDS.contains(virtual);
        if (nextHover != skipHovered) {
            skipHovered = nextHover;
            setCursor(nextHover ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
            repaint();
        }
    }

    private Point toVirtualPoint(Point panelPoint) {
        int panelW = getWidth();
        int panelH = getHeight();
        if (panelW <= 0 || panelH <= 0) {
            return null;
        }
        double scale = Math.min(
                (double) panelW / MainGame.WINDOW_WIDTH,
                (double) panelH / MainGame.WINDOW_HEIGHT
        );
        double offsetX = (panelW - MainGame.WINDOW_WIDTH * scale) / 2.0;
        double offsetY = (panelH - MainGame.WINDOW_HEIGHT * scale) / 2.0;
        int vx = (int) Math.round((panelPoint.x - offsetX) / scale);
        int vy = (int) Math.round((panelPoint.y - offsetY) / scale);
        return new Point(vx, vy);
    }

    private void installKeyBindings() {
        InputMap inputMap = getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = getActionMap();

        bindKey(inputMap, actionMap, KeyEvent.VK_SPACE, "cutsceneAdvanceSpace", this::advanceOrComplete);
        bindKey(inputMap, actionMap, KeyEvent.VK_ENTER, "cutsceneAdvanceEnter", this::advanceOrComplete);
        bindKey(inputMap, actionMap, KeyEvent.VK_F, "cutsceneAdvanceF", this::advanceOrComplete);
        bindKey(inputMap, actionMap, KeyEvent.VK_ESCAPE, "cutsceneSkipEsc", this::skipCutscene);
    }

    private static void bindKey(InputMap inputMap, ActionMap actionMap, int keyCode, String key, Runnable action) {
        inputMap.put(KeyStroke.getKeyStroke(keyCode, 0), key);
        actionMap.put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private BufferedImage getCachedImage(String path) {
        if (path == null || path.isBlank()) {
            return null;
        }
        if (!imageCache.containsKey(path)) {
            imageCache.put(path, AssetLoader.loadImage(path));
        }
        return imageCache.get(path);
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
            g2.setColor(Color.BLACK);
            g2.fillRect(0, 0, panelW, panelH);

            if (panelW != MainGame.WINDOW_WIDTH || panelH != MainGame.WINDOW_HEIGHT) {
                double scale = Math.min(
                        (double) panelW / MainGame.WINDOW_WIDTH,
                        (double) panelH / MainGame.WINDOW_HEIGHT
                );
                double offsetX = (panelW - MainGame.WINDOW_WIDTH * scale) / 2.0;
                double offsetY = (panelH - MainGame.WINDOW_HEIGHT * scale) / 2.0;
                g2.translate(offsetX, offsetY);
                g2.scale(scale, scale);
                g2.clipRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
            }

            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            CutsceneLine line = player.getCurrentLine();
            if (line != null) {
                drawBackground(g2, line.backgroundPath());
                drawDialogueBox(g2, line);
                drawPortrait(g2, line.portraitPath());
                drawTopBar(g2);
            }
        } finally {
            g2.dispose();
        }
    }

    private void drawBackground(Graphics2D g2, String backgroundPath) {
        int w = MainGame.WINDOW_WIDTH;
        int h = MainGame.WINDOW_HEIGHT;
        BufferedImage bg = getCachedImage(backgroundPath);
        if (bg != null) {
            if (bg.getWidth() <= 128 && bg.getHeight() <= 128) {
                // Small tiles are tiled across the frame for atmospheric Backrooms backdrops.
                drawTiledBackground(g2, bg, w, h);
            } else {
                double scale = Math.max((double) w / bg.getWidth(), (double) h / bg.getHeight());
                int drawW = (int) Math.round(bg.getWidth() * scale);
                int drawH = (int) Math.round(bg.getHeight() * scale);
                int drawX = (w - drawW) / 2;
                int drawY = (h - drawH) / 2;
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g2.drawImage(bg, drawX, drawY, drawW, drawH, null);
            }
            // Dim background CG slightly so dialogue and portraits remain high-contrast.
            g2.setColor(new Color(8, 7, 5, 130));
            g2.fillRect(0, 0, w, h);
        } else {
            g2.setPaint(new GradientPaint(0, 0, new Color(24, 21, 12), 0, h, new Color(7, 6, 4)));
            g2.fillRect(0, 0, w, h);
        }

        // Subtle CRT scanline texture
        g2.setColor(new Color(0, 0, 0, 28));
        for (int y = 0; y < h; y += 4) {
            g2.fillRect(0, y, w, 1);
        }

        // Bottom vignette behind the dialogue box
        g2.setPaint(new GradientPaint(0, h - 280, new Color(0, 0, 0, 0), 0, h, new Color(0, 0, 0, 215)));
        g2.fillRect(0, h - 280, w, 280);
    }

    private static void drawTiledBackground(Graphics2D g2, BufferedImage tile, int targetW, int targetH) {
        int scale = 3;
        int tw = tile.getWidth() * scale;
        int th = tile.getHeight() * scale;
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        for (int y = 0; y < targetH; y += th) {
            for (int x = 0; x < targetW; x += tw) {
                g2.drawImage(tile, x, y, tw, th, null);
            }
        }
    }

    private void drawPortrait(Graphics2D g2, String portraitPath) {
        BufferedImage portrait = getCachedImage(portraitPath);
        if (portrait == null) {
            return;
        }
        int frameSize = 136;
        int frameX = 58;
        int frameY = MainGame.WINDOW_HEIGHT - 164 - 22 + 14;

        g2.setPaint(new GradientPaint(frameX, frameY, new Color(34, 29, 20, 242),
                frameX, frameY + frameSize, new Color(14, 12, 8, 246)));
        g2.fillRoundRect(frameX, frameY, frameSize, frameSize, 8, 8);

        g2.setColor(BORDER_OUTER);
        g2.setStroke(new BasicStroke(2.5f));
        g2.drawRoundRect(frameX, frameY, frameSize, frameSize, 8, 8);
        g2.setColor(BORDER_INNER);
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(frameX + 3, frameY + 3, frameSize - 6, frameSize - 6, 6, 6);

        int padding = 14;
        double scale = Math.min(
                (double) (frameSize - padding * 2) / portrait.getWidth(),
                (double) (frameSize - padding * 2) / portrait.getHeight()
        );
        int drawW = (int) Math.round(portrait.getWidth() * scale);
        int drawH = (int) Math.round(portrait.getHeight() * scale);
        int drawX = frameX + (frameSize - drawW) / 2;
        int drawY = frameY + (frameSize - drawH) / 2;

        Object hint = portrait.getWidth() <= 128
                ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
                : RenderingHints.VALUE_INTERPOLATION_BILINEAR;
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, hint);
        g2.drawImage(portrait, drawX, drawY, drawW, drawH, null);
    }

    private void drawDialogueBox(Graphics2D g2, CutsceneLine line) {
        int boxX = 40;
        int boxW = MainGame.WINDOW_WIDTH - 80;
        int boxH = 164;
        int boxY = MainGame.WINDOW_HEIGHT - boxH - 22;

        boolean hasPortrait = getCachedImage(line.portraitPath()) != null;
        int textLeftPadding = hasPortrait ? 172 : 28;

        // Speaker nameplate tab
        if (line.speaker() != null && !line.speaker().isBlank()) {
            Font speakerFont = new Font(Font.MONOSPACED, Font.BOLD, 16);
            g2.setFont(speakerFont);
            FontMetrics fm = g2.getFontMetrics();
            int tabW = fm.stringWidth(line.speaker()) + 32;
            int tabH = 30;
            int tabX = boxX + 18;
            int tabY = boxY - tabH + 4;

            g2.setColor(SPEAKER_TAB_FILL);
            g2.fillRoundRect(tabX, tabY, tabW, tabH, 8, 8);
            g2.setColor(BORDER_INNER);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawRoundRect(tabX, tabY, tabW, tabH, 8, 8);

            g2.setColor(SPEAKER_TEXT);
            g2.drawString(line.speaker(), tabX + 16, tabY + 20);
        }

        // Main dialogue box
        g2.setColor(new Color(0, 0, 0, 170));
        g2.fillRoundRect(boxX + 4, boxY + 6, boxW, boxH, 12, 12);

        g2.setPaint(new GradientPaint(boxX, boxY, BOX_TOP, boxX, boxY + boxH, BOX_BOTTOM));
        g2.fillRoundRect(boxX, boxY, boxW, boxH, 12, 12);

        g2.setColor(BORDER_OUTER);
        g2.setStroke(new BasicStroke(3.5f));
        g2.drawRoundRect(boxX, boxY, boxW, boxH, 12, 12);

        g2.setColor(BORDER_INNER);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(boxX + 4, boxY + 4, boxW - 8, boxH - 8, 9, 9);

        // Dialogue text (word-wrapped)
        g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 19));
        g2.setColor(BODY_TEXT);
        int textX = boxX + textLeftPadding;
        int textMaxW = boxW - textLeftPadding - 28;
        int textY = boxY + 40;
        FontMetrics bodyFm = g2.getFontMetrics();
        List<String> wrappedLines = wrapText(player.getVisibleText(), bodyFm, textMaxW);
        int lineHeight = bodyFm.getHeight() + 4;
        for (int i = 0; i < Math.min(wrappedLines.size(), 4); i++) {
            g2.drawString(wrappedLines.get(i), textX, textY + i * lineHeight);
        }

        // Bottom hint bar inside box
        g2.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
        String slideCounter = (player.getCurrentIndex() + 1) + " / " + player.getTotalLines();
        g2.setColor(MUTED_TEXT);
        g2.drawString(slideCounter, textX, boxY + boxH - 16);

        String prompt = player.isLineFullyRevealed()
                ? (player.getCurrentIndex() + 1 == player.getTotalLines() ? "ENTER / CLICK  START RUN" : "SPACE / CLICK  NEXT")
                : "SPACE / CLICK  FAST-FORWARD";
        int pulseAlpha = player.isLineFullyRevealed()
                ? 170 + (int) Math.round(80 * (0.5 + 0.5 * Math.sin(elapsedSeconds * 5.0)))
                : 185;
        g2.setColor(new Color(SPEAKER_TEXT.getRed(), SPEAKER_TEXT.getGreen(), SPEAKER_TEXT.getBlue(), pulseAlpha));
        FontMetrics promptFm = g2.getFontMetrics();
        g2.drawString(prompt, boxX + boxW - promptFm.stringWidth(prompt) - 24, boxY + boxH - 16);
    }

    private void drawTopBar(Graphics2D g2) {
        g2.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
        g2.setColor(new Color(224, 214, 192, 190));
        if (!title.isBlank()) {
            g2.drawString(title, 28, 41);
        }

        Rectangle r = SKIP_BUTTON_BOUNDS;
        g2.setColor(skipHovered ? SKIP_FILL_HOVER : SKIP_FILL);
        g2.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
        g2.setColor(skipHovered ? SPEAKER_TEXT : BORDER_INNER);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);

        String label = "SKIP [ESC]";
        FontMetrics fm = g2.getFontMetrics();
        int tx = r.x + (r.width - fm.stringWidth(label)) / 2;
        int ty = r.y + (r.height - fm.getHeight()) / 2 + fm.getAscent();
        g2.setColor(skipHovered ? SPEAKER_TEXT : BODY_TEXT);
        g2.drawString(label, tx, ty);
    }

    private static List<String> wrapText(String text, FontMetrics fm, int maxWidth) {
        List<String> result = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return result;
        }
        for (String paragraph : text.split("\n", -1)) {
            if (paragraph.isEmpty()) {
                result.add("");
                continue;
            }
            StringBuilder current = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                String candidate = current.isEmpty() ? word : current + " " + word;
                if (fm.stringWidth(candidate) <= maxWidth || current.isEmpty()) {
                    current.setLength(0);
                    current.append(candidate);
                } else {
                    result.add(current.toString());
                    current.setLength(0);
                    current.append(word);
                }
            }
            if (!current.isEmpty()) {
                result.add(current.toString());
            }
        }
        return result;
    }
}
