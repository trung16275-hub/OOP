package screens.panels;

import audio.SoundId;
import audio.SoundService;
import game.MainGame;
import game.RunSummary;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

/**
 * Shared artwork-backed end screen displaying a Vietnamese run summary card,
 * a quick "CHƠI LẠI" action, and the primary "MÀN HÌNH CHÍNH" action.
 */
abstract class EndScreenPanel extends ArtworkMenuPanel {
    private static final double REF_IMAGE_WIDTH = 2752.0;
    private static final double REF_IMAGE_HEIGHT = 1536.0;

    // Normalized bounding box aligned to the centered MAIN MENU button in game_over_panel.png / game_win_panel.png
    private static final double MAIN_MENU_NORM_X = 1011.0 / REF_IMAGE_WIDTH;
    private static final double MAIN_MENU_NORM_Y = 1128.0 / REF_IMAGE_HEIGHT;
    private static final double MAIN_MENU_NORM_W = 730.0 / REF_IMAGE_WIDTH;
    private static final double MAIN_MENU_NORM_H = 196.0 / REF_IMAGE_HEIGHT;

    private static final int BTN_PLAY_AGAIN = 0;
    private static final int BTN_MAIN_MENU = 1;

    private final String fallbackTitle;
    private final Color fallbackTitleColor;
    private final RunSummary runSummary;
    private final boolean allowRetry;

    private int hoveredIndex = -1;
    private int pressedIndex = -1;
    private int selectedIndex;

    private final Rectangle playAgainButtonBounds = new Rectangle();
    private final Rectangle mainMenuButtonBounds = new Rectangle();
    private final Rectangle summaryCardBounds = new Rectangle();

    protected EndScreenPanel(MainGame mainFrame, String imagePath, String fallbackTitle,
                             Color fallbackTitleColor, RunSummary runSummary, boolean allowRetry) {
        super(mainFrame, imagePath, REF_IMAGE_WIDTH, REF_IMAGE_HEIGHT);
        this.fallbackTitle = fallbackTitle;
        this.fallbackTitleColor = fallbackTitleColor;
        this.runSummary = runSummary;
        this.allowRetry = allowRetry;
        this.selectedIndex = allowRetry ? BTN_PLAY_AGAIN : BTN_MAIN_MENU;

        installMouseListeners();
        installKeyBindings();
    }

    private void installMouseListeners() {
        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                updateHover(e.getPoint());
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                updateHover(e.getPoint());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (hoveredIndex != -1) {
                    hoveredIndex = -1;
                    setCursor(Cursor.getDefaultCursor());
                    repaint();
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                updateLayoutBounds(getWidth(), getHeight());
                int hit = findButtonAt(e.getPoint());
                if (hit != -1) {
                    pressedIndex = hit;
                    selectedIndex = hit;
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                updateLayoutBounds(getWidth(), getHeight());
                int pressed = pressedIndex;
                pressedIndex = -1;
                int released = findButtonAt(e.getPoint());
                updateHover(e.getPoint());
                repaint();
                if (pressed != -1 && pressed == released) {
                    activateButton(pressed);
                }
            }
        };

        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
    }

    private void installKeyBindings() {
        InputMap inputMap = getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = getActionMap();

        bindKey(inputMap, actionMap, KeyEvent.VK_UP, "endMovePrevUp", () -> moveSelection(-1));
        bindKey(inputMap, actionMap, KeyEvent.VK_W, "endMovePrevW", () -> moveSelection(-1));
        bindKey(inputMap, actionMap, KeyEvent.VK_LEFT, "endMovePrevLeft", () -> moveSelection(-1));
        bindKey(inputMap, actionMap, KeyEvent.VK_DOWN, "endMoveNextDown", () -> moveSelection(1));
        bindKey(inputMap, actionMap, KeyEvent.VK_S, "endMoveNextS", () -> moveSelection(1));
        bindKey(inputMap, actionMap, KeyEvent.VK_RIGHT, "endMoveNextRight", () -> moveSelection(1));
        bindKey(inputMap, actionMap, KeyEvent.VK_ENTER, "endConfirmEnter", () -> activateButton(selectedIndex));
        bindKey(inputMap, actionMap, KeyEvent.VK_SPACE, "endConfirmSpace", () -> activateButton(selectedIndex));
        bindKey(inputMap, actionMap, KeyEvent.VK_ESCAPE, "endReturnEsc", () -> activateButton(BTN_MAIN_MENU));
    }

    private void moveSelection(int delta) {
        if (!allowRetry) {
            return;
        }
        selectedIndex = (selectedIndex + delta + 2) % 2;
        hoveredIndex = selectedIndex;
        SoundService.play(SoundId.UI_HOVER);
        repaint();
    }

    private void activateButton(int index) {
        SoundService.play(SoundId.UI_CLICK);
        if (mainFrame == null) {
            return;
        }
        if (index == BTN_PLAY_AGAIN) {
            mainFrame.startGame();
        } else {
            mainFrame.showIntro();
        }
    }

    private void updateHover(Point p) {
        updateLayoutBounds(getWidth(), getHeight());
        int nextHover = findButtonAt(p);
        if (nextHover != hoveredIndex) {
            hoveredIndex = nextHover;
            if (nextHover != -1) {
                selectedIndex = nextHover;
                SoundService.play(SoundId.UI_HOVER);
            }
            setCursor(nextHover != -1 ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
            repaint();
        }
    }

    private int findButtonAt(Point p) {
        if (allowRetry && playAgainButtonBounds.contains(p)) {
            return BTN_PLAY_AGAIN;
        }
        if (mainMenuButtonBounds.contains(p)) {
            return BTN_MAIN_MENU;
        }
        return -1;
    }

    private void updateLayoutBounds(int panelW, int panelH) {
        if (panelW <= 0 || panelH <= 0) {
            return;
        }
        double uiScale = updateArtworkBounds(panelW, panelH);
        int bx = imageBounds.x + (int) Math.round(MAIN_MENU_NORM_X * imageBounds.width);
        int by = imageBounds.y + (int) Math.round(MAIN_MENU_NORM_Y * imageBounds.height);
        int bw = (int) Math.round(MAIN_MENU_NORM_W * imageBounds.width);
        int bh = (int) Math.round(MAIN_MENU_NORM_H * imageBounds.height);
        mainMenuButtonBounds.setBounds(bx, by, bw, bh);

        int retryW = Math.max(180, (int) Math.round(bw * 0.86));
        int retryH = Math.max(32, (int) Math.round(36 * uiScale));
        int retryX = bx + (bw - retryW) / 2;
        int retryY = by - retryH - Math.max(10, (int) Math.round(14 * uiScale));
        playAgainButtonBounds.setBounds(retryX, retryY, retryW, retryH);

        int cardW = Math.max(280, (int) Math.round(410 * uiScale));
        int cardH = Math.max(46, (int) Math.round(52 * uiScale));
        int cardX = (panelW - cardW) / 2;
        int cardY = retryY - cardH - Math.max(10, (int) Math.round(12 * uiScale));
        summaryCardBounds.setBounds(cardX, cardY, cardW, cardH);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int panelW = getWidth();
        int panelH = getHeight();
        if (panelW <= 0 || panelH <= 0) {
            return;
        }

        updateLayoutBounds(panelW, panelH);
        double uiScale = Math.min(panelW / (double) MainGame.WINDOW_WIDTH, panelH / (double) MainGame.WINDOW_HEIGHT);

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            g2.setColor(Color.BLACK);
            g2.fillRect(0, 0, panelW, panelH);

            BufferedImage bg = getScaledBackground(imageBounds.width, imageBounds.height);
            if (bg != null) {
                g2.drawImage(bg, imageBounds.x, imageBounds.y, null);
                drawRunSummaryCard(g2, uiScale);
                drawPlayAgainButton(g2, uiScale);
                drawMainMenuArtworkHighlight(g2);
            } else {
                drawFallbackScreen(g2, panelW, panelH, uiScale);
            }
        } finally {
            g2.dispose();
        }
    }

    private void drawRunSummaryCard(Graphics2D g2, double uiScale) {
        if (runSummary == null) {
            return;
        }
        Rectangle c = summaryCardBounds;
        int arc = Math.max(6, (int) Math.round(8 * uiScale));
        g2.setColor(new Color(18, 15, 11, 212));
        g2.fillRoundRect(c.x, c.y, c.width, c.height, arc, arc);
        g2.setColor(BUTTON_BORDER_LIGHT);
        g2.setStroke(new BasicStroke(Math.max(1.2f, (float) (1.6 * uiScale))));
        g2.drawRoundRect(c.x, c.y, c.width, c.height, arc, arc);

        Font headerFont = new Font(Font.SANS_SERIF, Font.BOLD, Math.max(11, (int) Math.round(12 * uiScale)));
        Font statFont = new Font(Font.SANS_SERIF, Font.BOLD, Math.max(12, (int) Math.round(14 * uiScale)));

        g2.setFont(headerFont);
        String header = "TỔNG KẾT CHUYẾN THÁM HIỂM";
        FontMetrics hFm = g2.getFontMetrics();
        g2.setColor(HOVER_FRAME);
        g2.drawString(header, c.x + (c.width - hFm.stringWidth(header)) / 2,
                c.y + Math.max(14, (int) Math.round(18 * uiScale)));

        g2.setFont(statFont);
        String stats = "Tầng: " + runSummary.floorReached() + "/3   ·   Tiêu diệt: "
                + runSummary.kills() + "   ·   Thời gian: " + runSummary.formattedDuration();
        FontMetrics sFm = g2.getFontMetrics();
        g2.setColor(new Color(236, 228, 206));
        g2.drawString(stats, c.x + (c.width - sFm.stringWidth(stats)) / 2,
                c.y + c.height - Math.max(10, (int) Math.round(12 * uiScale)));
    }

    private void drawPlayAgainButton(Graphics2D g2, double uiScale) {
        if (!allowRetry) {
            return;
        }
        boolean hovered = hoveredIndex == BTN_PLAY_AGAIN || selectedIndex == BTN_PLAY_AGAIN;
        boolean pressed = pressedIndex == BTN_PLAY_AGAIN && hoveredIndex == BTN_PLAY_AGAIN;
        drawStyledButton(g2, playAgainButtonBounds, "CHƠI LẠI", hovered, pressed, uiScale, 16);
    }

    private void drawMainMenuArtworkHighlight(Graphics2D g2) {
        if (hoveredIndex != BTN_MAIN_MENU && selectedIndex != BTN_MAIN_MENU && pressedIndex != BTN_MAIN_MENU) {
            return;
        }
        drawArtworkButtonHighlight(g2, mainMenuButtonBounds, pressedIndex == BTN_MAIN_MENU, 0.18);
    }

    private void drawFallbackScreen(Graphics2D g2, int panelW, int panelH, double uiScale) {
        g2.setColor(new Color(22, 20, 14));
        g2.fillRect(0, 0, panelW, panelH);

        Font titleFont = new Font(Font.SANS_SERIF, Font.BOLD, Math.max(28, (int) Math.round(52 * uiScale)));
        g2.setFont(titleFont);
        FontMetrics fm = g2.getFontMetrics();
        int tx = (panelW - fm.stringWidth(fallbackTitle)) / 2;
        int ty = (int) Math.round(200 * uiScale);
        g2.setColor(Color.BLACK);
        g2.drawString(fallbackTitle, tx + 3, ty + 3);
        g2.setColor(fallbackTitleColor);
        g2.drawString(fallbackTitle, tx, ty);

        drawRunSummaryCard(g2, uiScale);
        drawPlayAgainButton(g2, uiScale);
        boolean menuHovered = hoveredIndex == BTN_MAIN_MENU || selectedIndex == BTN_MAIN_MENU;
        boolean menuPressed = pressedIndex == BTN_MAIN_MENU && hoveredIndex == BTN_MAIN_MENU;
        drawStyledButton(g2, mainMenuButtonBounds, "MÀN HÌNH CHÍNH", menuHovered, menuPressed, uiScale, 20);
    }
}
