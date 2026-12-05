package screens.panels;

import audio.SoundId;
import audio.SoundService;
import game.MainGame;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import javax.swing.*;

abstract class EndScreenPanel extends ArtworkMenuPanel {
    private static final double REF_IMAGE_WIDTH = 2752.0;
    private static final double REF_IMAGE_HEIGHT = 1536.0;

    // Normalized bounding box aligned to the centered MAIN MENU button in game_over_panel.png / game_win_panel.png
    private static final double MAIN_MENU_NORM_X = 1011.0 / REF_IMAGE_WIDTH;
    private static final double MAIN_MENU_NORM_Y = 1128.0 / REF_IMAGE_HEIGHT;
    private static final double MAIN_MENU_NORM_W = 730.0 / REF_IMAGE_WIDTH;
    private static final double MAIN_MENU_NORM_H = 196.0 / REF_IMAGE_HEIGHT;

    private final String fallbackTitle;
    private final Color fallbackTitleColor;

    private boolean buttonHovered;
    private boolean buttonPressed;

    private final Rectangle mainMenuButtonBounds = new Rectangle();

    protected EndScreenPanel(MainGame mainFrame, String imagePath, String fallbackTitle, Color fallbackTitleColor) {
        super(mainFrame, imagePath, REF_IMAGE_WIDTH, REF_IMAGE_HEIGHT);
        this.fallbackTitle = fallbackTitle;
        this.fallbackTitleColor = fallbackTitleColor;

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
                if (buttonHovered) {
                    buttonHovered = false;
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
                if (mainMenuButtonBounds.contains(e.getPoint())) {
                    buttonPressed = true;
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                updateLayoutBounds(getWidth(), getHeight());
                boolean wasPressed = buttonPressed;
                buttonPressed = false;
                boolean inside = mainMenuButtonBounds.contains(e.getPoint());
                updateHover(e.getPoint());
                repaint();
                if (wasPressed && inside) {
                    returnToMainMenu();
                }
            }
        };

        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
    }

    private void installKeyBindings() {
        InputMap inputMap = getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = getActionMap();

        bindKey(inputMap, actionMap, KeyEvent.VK_ENTER, "returnMenuEnter", this::returnToMainMenu);
        bindKey(inputMap, actionMap, KeyEvent.VK_SPACE, "returnMenuSpace", this::returnToMainMenu);
        bindKey(inputMap, actionMap, KeyEvent.VK_ESCAPE, "returnMenuEscape", this::returnToMainMenu);
    }

    private void returnToMainMenu() {
        SoundService.play(SoundId.UI_CLICK);
        if (mainFrame != null) {
            mainFrame.showIntro();
        }
    }

    private void updateHover(Point p) {
        updateLayoutBounds(getWidth(), getHeight());
        boolean nextHover = mainMenuButtonBounds.contains(p);
        if (nextHover != buttonHovered) {
            buttonHovered = nextHover;
            if (nextHover) {
                SoundService.play(SoundId.UI_HOVER);
            }
            setCursor(nextHover ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
            repaint();
        }
    }

    private void updateLayoutBounds(int panelW, int panelH) {
        if (panelW <= 0 || panelH <= 0) {
            return;
        }
        updateArtworkBounds(panelW, panelH);
        int bx = imageBounds.x + (int) Math.round(MAIN_MENU_NORM_X * imageBounds.width);
        int by = imageBounds.y + (int) Math.round(MAIN_MENU_NORM_Y * imageBounds.height);
        int bw = (int) Math.round(MAIN_MENU_NORM_W * imageBounds.width);
        int bh = (int) Math.round(MAIN_MENU_NORM_H * imageBounds.height);
        mainMenuButtonBounds.setBounds(bx, by, bw, bh);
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

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            g2.setColor(Color.BLACK);
            g2.fillRect(0, 0, panelW, panelH);

            BufferedImage bg = getScaledBackground(imageBounds.width, imageBounds.height);
            if (bg != null) {
                g2.drawImage(bg, imageBounds.x, imageBounds.y, null);
                drawArtworkButtonHighlight(g2);
            } else {
                drawFallbackScreen(g2, panelW, panelH);
            }
        } finally {
            g2.dispose();
        }
    }

    private void drawArtworkButtonHighlight(Graphics2D g2) {
        if (!buttonHovered && !buttonPressed) {
            return;
        }
        drawArtworkButtonHighlight(g2, mainMenuButtonBounds, buttonPressed && buttonHovered, 0.18);
    }

    private void drawFallbackScreen(Graphics2D g2, int panelW, int panelH) {
        g2.setColor(new Color(22, 20, 14));
        g2.fillRect(0, 0, panelW, panelH);

        double uiScale = Math.min(panelW / (double) MainGame.WINDOW_WIDTH, panelH / (double) MainGame.WINDOW_HEIGHT);
        Font titleFont = new Font(Font.SANS_SERIF, Font.BOLD, Math.max(28, (int) Math.round(52 * uiScale)));
        g2.setFont(titleFont);
        FontMetrics fm = g2.getFontMetrics();
        int tx = (panelW - fm.stringWidth(fallbackTitle)) / 2;
        int ty = (int) Math.round(210 * uiScale);
        g2.setColor(Color.BLACK);
        g2.drawString(fallbackTitle, tx + 3, ty + 3);
        g2.setColor(fallbackTitleColor);
        g2.drawString(fallbackTitle, tx, ty);

        boolean pressed = buttonPressed && buttonHovered;
        drawStyledButton(g2, mainMenuButtonBounds, "MÀN HÌNH CHÍNH", buttonHovered, pressed, uiScale, 20);
    }
}
