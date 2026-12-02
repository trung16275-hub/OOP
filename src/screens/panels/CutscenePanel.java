package screens.panels;

import game.MainGame;
import screens.AssetLoader;
import story.CutsceneChoice;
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
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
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
 * typewriter dialogue, optional choice prompts, and skip/advance controls.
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
    private static final Color CHOICE_FILL = new Color(24, 20, 14, 236);
    private static final Color CHOICE_FILL_SELECTED = new Color(64, 49, 28, 246);
    private static final Color CHOICE_GLOW = new Color(255, 206, 92, 85);

    private static final int BOX_X = 40;
    private static final int BOX_W = MainGame.WINDOW_WIDTH - 80;
    private static final int BOX_H = 164;
    private static final int BOX_Y = MainGame.WINDOW_HEIGHT - BOX_H - 22;

    private static final Rectangle SKIP_BUTTON_BOUNDS = new Rectangle(MainGame.WINDOW_WIDTH - 156, 20, 132, 32);

    private final MainGame mainFrame;
    private final String title;
    private final CutscenePlayer player;
    private final Consumer<String> onComplete;
    private final Map<String, BufferedImage> imageCache = new HashMap<>();
    private final List<Rectangle> choiceBounds = new ArrayList<>();
    private final Timer timer;

    private boolean completed;
    private boolean skipHovered;
    private int hoveredChoiceIndex = -1;
    private double elapsedSeconds;

    /**
     * Creates a full-screen cutscene panel with a simple completion callback.
     */
    public CutscenePanel(MainGame mainFrame, String title, List<CutsceneLine> lines, Runnable onComplete) {
        this(mainFrame, title, lines, outcome -> {
            if (onComplete != null) {
                onComplete.run();
            }
        });
    }

    /**
     * Creates a full-screen cutscene panel that receives the final completion outcome.
     *
     * @param mainFrame  parent window (nullable for standalone usage/tests)
     * @param title      header label shown at top-left (for example {@code "PROLOGUE"})
     * @param lines      ordered cutscene slides
     * @param onComplete callback invoked once with the cutscene outcome when finished or skipped
     */
    public CutscenePanel(MainGame mainFrame, String title, List<CutsceneLine> lines, Consumer<String> onComplete) {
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
        hoveredChoiceIndex = -1;
        if (player.isFinished()) {
            finishCutscene();
        } else {
            repaint();
        }
    }

    private void moveChoice(int delta) {
        if (!player.isChoicePromptVisible()) {
            return;
        }
        player.moveChoiceSelection(delta);
        repaint();
    }

    private void chooseIndex(int index) {
        if (!player.isChoicePromptVisible()) {
            return;
        }
        player.choose(index);
        hoveredChoiceIndex = -1;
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
            onComplete.accept(player.getOutcome());
        }
    }

    private void installMouseListeners() {
        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                updateHoverState(e.getPoint());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (skipHovered || hoveredChoiceIndex != -1) {
                    skipHovered = false;
                    hoveredChoiceIndex = -1;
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
                    return;
                }
                if (player.isChoicePromptVisible()) {
                    int choiceIdx = findChoiceAt(virtual);
                    if (choiceIdx != -1) {
                        chooseIndex(choiceIdx);
                    }
                    return;
                }
                advanceOrComplete();
            }
        };
        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
    }

    private void updateHoverState(Point panelPoint) {
        Point virtual = toVirtualPoint(panelPoint);
        boolean nextSkip = virtual != null && SKIP_BUTTON_BOUNDS.contains(virtual);
        int nextChoice = player.isChoicePromptVisible() ? findChoiceAt(virtual) : -1;

        boolean changed = (nextSkip != skipHovered) || (nextChoice != hoveredChoiceIndex);
        skipHovered = nextSkip;
        hoveredChoiceIndex = nextChoice;
        if (nextChoice != -1) {
            player.setSelectedChoiceIndex(nextChoice);
        }
        if (changed) {
            boolean interactive = nextSkip || nextChoice != -1;
            setCursor(interactive ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
            repaint();
        }
    }

    private int findChoiceAt(Point virtual) {
        if (virtual == null) {
            return -1;
        }
        rebuildChoiceBounds();
        for (int i = 0; i < choiceBounds.size(); i++) {
            if (choiceBounds.get(i).contains(virtual)) {
                return i;
            }
        }
        return -1;
    }

    private void rebuildChoiceBounds() {
        choiceBounds.clear();
        if (!player.isChoicePromptVisible()) {
            return;
        }
        List<CutsceneChoice> choices = player.getCurrentLine().choices();
        int btnW = 540;
        int btnH = 48;
        int gap = 14;
        int totalH = choices.size() * btnH + Math.max(0, choices.size() - 1) * gap;
        int topSafe = 74;
        int bottomSafe = BOX_Y - 38;
        int startY = topSafe + Math.max(0, (bottomSafe - topSafe - totalH) / 2);
        int btnX = (MainGame.WINDOW_WIDTH - btnW) / 2;

        for (int i = 0; i < choices.size(); i++) {
            choiceBounds.add(new Rectangle(btnX, startY + i * (btnH + gap), btnW, btnH));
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
        bindKey(inputMap, actionMap, KeyEvent.VK_UP, "cutsceneChoiceUp", () -> moveChoice(-1));
        bindKey(inputMap, actionMap, KeyEvent.VK_W, "cutsceneChoiceUpW", () -> moveChoice(-1));
        bindKey(inputMap, actionMap, KeyEvent.VK_DOWN, "cutsceneChoiceDown", () -> moveChoice(1));
        bindKey(inputMap, actionMap, KeyEvent.VK_S, "cutsceneChoiceDownS", () -> moveChoice(1));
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
                if (player.isChoicePromptVisible()) {
                    drawChoiceOverlay(g2, line.choices());
                }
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
            g2.setColor(new Color(8, 7, 5, 86));
            g2.fillRect(0, 0, w, h);
        } else {
            g2.setPaint(new GradientPaint(0, 0, new Color(24, 21, 12), 0, h, new Color(7, 6, 4)));
            g2.fillRect(0, 0, w, h);
        }

        // Subtle CRT scanline texture
        g2.setColor(new Color(0, 0, 0, 24));
        for (int y = 0; y < h; y += 4) {
            g2.fillRect(0, y, w, 1);
        }

        // Bottom vignette behind the dialogue box
        g2.setPaint(new GradientPaint(0, h - 260, new Color(0, 0, 0, 0), 0, h, new Color(0, 0, 0, 210)));
        g2.fillRect(0, h - 260, w, 260);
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

    private void drawChoiceOverlay(Graphics2D g2, List<CutsceneChoice> choices) {
        rebuildChoiceBounds();

        g2.setColor(new Color(6, 5, 4, 115));
        g2.fillRect(0, 0, MainGame.WINDOW_WIDTH, BOX_Y - 12);

        Font choiceFont = new Font(Font.MONOSPACED, Font.BOLD, 17);
        g2.setFont(choiceFont);
        FontMetrics fm = g2.getFontMetrics();
        int selected = player.getSelectedChoiceIndex();

        for (int i = 0; i < choices.size() && i < choiceBounds.size(); i++) {
            Rectangle r = choiceBounds.get(i);
            boolean isSelected = (i == selected);

            if (isSelected) {
                g2.setColor(CHOICE_GLOW);
                g2.setStroke(new BasicStroke(5f));
                g2.drawRoundRect(r.x - 2, r.y - 2, r.width + 4, r.height + 4, 12, 12);
            }

            g2.setColor(new Color(0, 0, 0, 170));
            g2.fillRoundRect(r.x + 3, r.y + 4, r.width, r.height, 10, 10);

            g2.setColor(isSelected ? CHOICE_FILL_SELECTED : CHOICE_FILL);
            g2.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);

            g2.setColor(isSelected ? SPEAKER_TEXT : BORDER_INNER);
            g2.setStroke(new BasicStroke(isSelected ? 2.2f : 1.5f));
            g2.drawRoundRect(r.x, r.y, r.width, r.height, 10, 10);

            if (isSelected) {
                int cx = r.x + 22;
                int cy = r.y + r.height / 2;
                Polygon caret = new Polygon(
                        new int[]{cx, cx + 10, cx},
                        new int[]{cy - 6, cy, cy + 6},
                        3
                );
                g2.setColor(SPEAKER_TEXT);
                g2.fillPolygon(caret);
            }

            String text = (i + 1) + ". " + choices.get(i).label();
            int tx = r.x + (r.width - fm.stringWidth(text)) / 2;
            int ty = r.y + (r.height - fm.getHeight()) / 2 + fm.getAscent();
            g2.setColor(isSelected ? SPEAKER_TEXT : BODY_TEXT);
            g2.drawString(text, tx, ty);
        }
    }

    private void drawPortrait(Graphics2D g2, String portraitPath) {
        BufferedImage portrait = getCachedImage(portraitPath);
        if (portrait == null) {
            return;
        }
        int frameSize = 136;
        int frameX = BOX_X + 18;
        int frameY = BOX_Y + 14;

        g2.setPaint(new GradientPaint(frameX, frameY, new Color(34, 29, 20, 242),
                frameX, frameY + frameSize, new Color(14, 12, 8, 246)));
        g2.fillRoundRect(frameX, frameY, frameSize, frameSize, 8, 8);

        boolean smallSprite = portrait.getWidth() <= 128 && portrait.getHeight() <= 128;
        int padding = smallSprite ? 14 : 4;
        int innerSize = frameSize - padding * 2;
        double scale = smallSprite
                ? Math.min((double) innerSize / portrait.getWidth(), (double) innerSize / portrait.getHeight())
                : Math.max((double) innerSize / portrait.getWidth(), (double) innerSize / portrait.getHeight());
        int drawW = (int) Math.round(portrait.getWidth() * scale);
        int drawH = (int) Math.round(portrait.getHeight() * scale);
        int drawX = frameX + (frameSize - drawW) / 2;
        int drawY = frameY + (frameSize - drawH) / 2;

        Shape oldClip = g2.getClip();
        g2.clip(new RoundRectangle2D.Double(frameX + 4, frameY + 4, frameSize - 8, frameSize - 8, 6, 6));
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                smallSprite ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
                        : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.drawImage(portrait, drawX, drawY, drawW, drawH, null);
        g2.setClip(oldClip);

        g2.setColor(BORDER_OUTER);
        g2.setStroke(new BasicStroke(2.5f));
        g2.drawRoundRect(frameX, frameY, frameSize, frameSize, 8, 8);
        g2.setColor(BORDER_INNER);
        g2.setStroke(new BasicStroke(1.2f));
        g2.drawRoundRect(frameX + 3, frameY + 3, frameSize - 6, frameSize - 6, 6, 6);
    }

    private void drawDialogueBox(Graphics2D g2, CutsceneLine line) {
        boolean hasPortrait = getCachedImage(line.portraitPath()) != null;
        int textLeftPadding = hasPortrait ? 172 : 28;

        // Speaker nameplate tab
        if (line.speaker() != null && !line.speaker().isBlank()) {
            Font speakerFont = new Font(Font.MONOSPACED, Font.BOLD, 16);
            g2.setFont(speakerFont);
            FontMetrics fm = g2.getFontMetrics();
            int tabW = fm.stringWidth(line.speaker()) + 32;
            int tabH = 30;
            int tabX = BOX_X + 18;
            int tabY = BOX_Y - tabH + 4;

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
        g2.fillRoundRect(BOX_X + 4, BOX_Y + 6, BOX_W, BOX_H, 12, 12);

        g2.setPaint(new GradientPaint(BOX_X, BOX_Y, BOX_TOP, BOX_X, BOX_Y + BOX_H, BOX_BOTTOM));
        g2.fillRoundRect(BOX_X, BOX_Y, BOX_W, BOX_H, 12, 12);

        g2.setColor(BORDER_OUTER);
        g2.setStroke(new BasicStroke(3.5f));
        g2.drawRoundRect(BOX_X, BOX_Y, BOX_W, BOX_H, 12, 12);

        g2.setColor(BORDER_INNER);
        g2.setStroke(new BasicStroke(1.5f));
        g2.drawRoundRect(BOX_X + 4, BOX_Y + 4, BOX_W - 8, BOX_H - 8, 9, 9);

        // Dialogue text (word-wrapped)
        g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 19));
        g2.setColor(BODY_TEXT);
        int textX = BOX_X + textLeftPadding;
        int textMaxW = BOX_W - textLeftPadding - 28;
        int textY = BOX_Y + 40;
        FontMetrics bodyFm = g2.getFontMetrics();
        List<String> wrappedLines = wrapText(player.getVisibleText(), bodyFm, textMaxW);
        int lineHeight = bodyFm.getHeight() + 4;
        for (int i = 0; i < Math.min(wrappedLines.size(), 4); i++) {
            g2.drawString(wrappedLines.get(i), textX, textY + i * lineHeight);
        }

        // Bottom hint bar inside box
        g2.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
        if (!player.isBranching()) {
            String slideCounter = (player.getCurrentIndex() + 1) + " / " + player.getTotalLines();
            g2.setColor(MUTED_TEXT);
            g2.drawString(slideCounter, textX, BOX_Y + BOX_H - 16);
        }

        String prompt;
        if (player.isChoicePromptVisible()) {
            prompt = "W / S  SELECT    ENTER / CLICK  CONFIRM";
        } else if (!player.isLineFullyRevealed()) {
            prompt = "SPACE / CLICK  FAST-FORWARD";
        } else if (line.endOutcome() != null || (!player.isBranching() && player.getCurrentIndex() + 1 == player.getTotalLines())) {
            prompt = "ENTER / CLICK  CONTINUE";
        } else {
            prompt = "SPACE / CLICK  NEXT";
        }
        int pulseAlpha = player.isLineFullyRevealed()
                ? 170 + (int) Math.round(80 * (0.5 + 0.5 * Math.sin(elapsedSeconds * 5.0)))
                : 185;
        g2.setColor(new Color(SPEAKER_TEXT.getRed(), SPEAKER_TEXT.getGreen(), SPEAKER_TEXT.getBlue(), pulseAlpha));
        FontMetrics promptFm = g2.getFontMetrics();
        g2.drawString(prompt, BOX_X + BOX_W - promptFm.stringWidth(prompt) - 24, BOX_Y + BOX_H - 16);
    }

    private void drawTopBar(Graphics2D g2) {
        g2.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
        if (!title.isBlank()) {
            g2.setColor(new Color(0, 0, 0, 160));
            g2.drawString(title, 29, 42);
            g2.setColor(new Color(235, 226, 204, 225));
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
