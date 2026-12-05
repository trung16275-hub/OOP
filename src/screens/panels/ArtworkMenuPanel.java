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
    protected static final Color BUTTON_FILL = UiMenuWidgets.BUTTON_FILL;
    protected static final Color BUTTON_FILL_HOVER = UiMenuWidgets.BUTTON_FILL_HOVER;
    protected static final Color BUTTON_FILL_PRESSED = UiMenuWidgets.BUTTON_FILL_PRESSED;
    protected static final Color BUTTON_BORDER_DARK = UiMenuWidgets.BUTTON_BORDER_DARK;
    protected static final Color BUTTON_BORDER_LIGHT = UiMenuWidgets.BUTTON_BORDER_LIGHT;
    protected static final Color TITLE_CRIMSON = UiMenuWidgets.TITLE_CRIMSON;
    protected static final Color HOVER_FRAME = UiMenuWidgets.HOVER_FRAME;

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
        UiMenuWidgets.drawArtworkButtonHighlight(g2, r, isPressed, caretGapRatio);
    }

    protected static void drawStyledButton(Graphics2D g2, Rectangle r, String text,
                                         boolean hovered, boolean pressed, double uiScale, int fontSizeBase) {
        UiMenuWidgets.drawStyledButton(g2, r, text, hovered, pressed, uiScale, fontSizeBase);
    }
}
