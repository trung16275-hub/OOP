package screens.panels;

import game.MainGame;
import screens.AssetLoader;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;

/**
 * Shared base panel for artwork-backed menu and end screens ({@link IntroPanel}, {@link EndScreenPanel}),
 * centralizing responsive progressive downscaling, pixel-inspired button framing, and key binding helpers.
 */
abstract class ArtworkMenuPanel extends JPanel {
    protected static final Color BUTTON_FILL = new Color(188, 148, 104);
    protected static final Color BUTTON_FILL_HOVER = new Color(214, 174, 122);
    protected static final Color BUTTON_FILL_PRESSED = new Color(150, 114, 76);
    protected static final Color BUTTON_BORDER_DARK = new Color(78, 54, 38);
    protected static final Color BUTTON_BORDER_LIGHT = new Color(224, 186, 138);
    protected static final Color TITLE_CRIMSON = new Color(196, 52, 46);
    protected static final Color HOVER_WASH = new Color(255, 226, 135, 48);
    protected static final Color HOVER_GLOW = new Color(255, 196, 72, 95);
    protected static final Color HOVER_FRAME = new Color(255, 232, 146, 230);
    protected static final Color PRESSED_WASH = new Color(0, 0, 0, 72);
    protected static final Color PRESSED_FRAME = new Color(212, 152, 68, 220);

    protected final MainGame mainFrame;
    protected final BufferedImage backgroundImage;
    private final double refImageWidth;
    private final double refImageHeight;

    protected final Rectangle imageBounds = new Rectangle();
    private BufferedImage scaledBackground;
    private int scaledWidth = -1;
    private int scaledHeight = -1;

    protected ArtworkMenuPanel(MainGame mainFrame, String imagePath, double refImageWidth, double refImageHeight) {
        this.mainFrame = mainFrame;
        this.backgroundImage = AssetLoader.loadImage(imagePath);
        this.refImageWidth = refImageWidth;
        this.refImageHeight = refImageHeight;

        setPreferredSize(new Dimension(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT));
        setBackground(Color.BLACK);
        setFocusable(true);
        setLayout(null);
    }

    protected static void bindKey(InputMap inputMap, ActionMap actionMap, int keyCode, String key, Runnable action) {
        inputMap.put(KeyStroke.getKeyStroke(keyCode, 0), key);
        actionMap.put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    protected final double updateArtworkBounds(int panelW, int panelH) {
        double imgW = backgroundImage != null ? backgroundImage.getWidth() : refImageWidth;
        double imgH = backgroundImage != null ? backgroundImage.getHeight() : refImageHeight;
        double panelAspect = (double) panelW / panelH;

        double scale = (panelAspect >= 1.5 && panelAspect <= 2.1)
                ? Math.max(panelW / imgW, panelH / imgH)
                : Math.min(panelW / imgW, panelH / imgH);

        int drawW = (int) Math.round(imgW * scale);
        int drawH = (int) Math.round(imgH * scale);
        int drawX = (panelW - drawW) / 2;
        int drawY = (panelH - drawH) / 2;
        imageBounds.setBounds(drawX, drawY, drawW, drawH);
        return Math.min(panelW / (double) MainGame.WINDOW_WIDTH, panelH / (double) MainGame.WINDOW_HEIGHT);
    }

    protected BufferedImage getScaledBackground(int targetW, int targetH) {
        if (backgroundImage == null || targetW <= 0 || targetH <= 0) {
            return null;
        }
        if (scaledBackground != null && scaledWidth == targetW && scaledHeight == targetH) {
            return scaledBackground;
        }

        BufferedImage current = backgroundImage;
        int w = current.getWidth();
        int h = current.getHeight();

        while (w / 2 >= targetW && h / 2 >= targetH) {
            w = Math.max(targetW, w / 2);
            h = Math.max(targetH, h / 2);
            current = scaleStep(current, w, h, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        }

        if (w != targetW || h != targetH) {
            current = scaleStep(current, targetW, targetH, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        }

        scaledBackground = current;
        scaledWidth = targetW;
        scaledHeight = targetH;
        return scaledBackground;
    }

    private static BufferedImage scaleStep(BufferedImage src, int w, int h, Object interpolationHint) {
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, interpolationHint);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(src, 0, 0, w, h, null);
        } finally {
            g.dispose();
        }
        return dst;
    }

    protected static void drawArtworkButtonHighlight(Graphics2D g2, Rectangle r, boolean isPressed, double caretGapRatio) {
        int inset = Math.max(1, Math.round(r.height * 0.03f));
        int x = r.x + inset;
        int y = r.y + inset;
        int w = r.width - inset * 2;
        int h = r.height - inset * 2;
        int arc = Math.max(4, Math.round(r.height * 0.12f));

        g2.setColor(HOVER_GLOW);
        g2.setStroke(new BasicStroke(Math.max(3f, r.height * 0.08f)));
        g2.drawRoundRect(x - 1, y - 1, w + 2, h + 2, arc + 2, arc + 2);

        g2.setColor(isPressed ? PRESSED_WASH : HOVER_WASH);
        g2.fillRoundRect(x, y, w, h, arc, arc);

        g2.setColor(isPressed ? PRESSED_FRAME : HOVER_FRAME);
        g2.setStroke(new BasicStroke(Math.max(2f, r.height * 0.045f)));
        g2.drawRoundRect(x, y, w, h, arc, arc);

        int caretSize = Math.max(8, Math.round(r.height * 0.24f));
        int caretGap = Math.max(10, (int) Math.round(r.height * caretGapRatio));
        int tipX = r.x - caretGap + (isPressed ? 2 : 0);
        int centerY = r.y + r.height / 2;
        Polygon caret = new Polygon(
                new int[]{tipX - caretSize, tipX, tipX - caretSize},
                new int[]{centerY - caretSize / 2, centerY, centerY + caretSize / 2},
                3
        );
        g2.setColor(new Color(0, 0, 0, 160));
        g2.translate(2, 2);
        g2.fillPolygon(caret);
        g2.translate(-2, -2);
        g2.setColor(isPressed ? PRESSED_FRAME : HOVER_FRAME);
        g2.fillPolygon(caret);
    }

    protected static void drawStyledButton(Graphics2D g2, Rectangle r, String text,
                                         boolean hovered, boolean pressed, double uiScale, int fontSizeBase) {
        int arc = Math.max(4, (int) Math.round(6 * uiScale));

        g2.setColor(BUTTON_BORDER_DARK);
        g2.fillRoundRect(r.x, r.y + 3, r.width, r.height, arc, arc);

        Color fill = pressed ? BUTTON_FILL_PRESSED : (hovered ? BUTTON_FILL_HOVER : BUTTON_FILL);
        int offsetY = pressed ? 2 : 0;
        g2.setColor(fill);
        g2.fillRoundRect(r.x, r.y + offsetY, r.width, r.height - 2, arc, arc);

        g2.setColor(hovered ? HOVER_FRAME : BUTTON_BORDER_LIGHT);
        g2.setStroke(new BasicStroke(Math.max(1.5f, (float) (2.0 * uiScale))));
        g2.drawRoundRect(r.x + 1, r.y + offsetY + 1, r.width - 2, r.height - 4, arc, arc);

        Font btnFont = new Font("Monospaced", Font.BOLD, Math.max(13, (int) Math.round(fontSizeBase * uiScale)));
        g2.setFont(btnFont);
        FontMetrics fm = g2.getFontMetrics();
        int tx = r.x + (r.width - fm.stringWidth(text)) / 2;
        int ty = r.y + offsetY + (r.height - 2 - fm.getHeight()) / 2 + fm.getAscent();
        g2.setColor(new Color(20, 14, 10));
        g2.drawString(text, tx, ty);
    }
}
