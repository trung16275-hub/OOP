package screens.effects;

import screens.assets.AssetLoader;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/**
 * Renders Floor 1 Smiler apparitions in darkness and the blackout death jumpscare.
 */
public final class SmilerRenderer {
    private static final String APPARITION_ASSET = "/floors/floor1/smiler_dark.jpg";
    private static final double APPARITION_TARGET_WIDTH = 70.0;
    private static final double APPARITION_TARGET_HEIGHT = 46.0;
    private static final int BLACK_CUTOFF = 24;
    private static final int BRIGHTNESS_RANGE = 255 - BLACK_CUTOFF;
    private static final float JUMPSCARE_CUTOFF = 0.86f;

    private static final Color EYE_HAZE_COLOR = new Color(175, 172, 148, 17);
    private static final Color EYE_COLOR = new Color(217, 212, 192);
    private static final Color PUPIL_COLOR = new Color(21, 20, 17);
    private static final Color MOUTH_COLOR = new Color(10, 8, 7);
    private static final Color UPPER_TEETH_COLOR = new Color(201, 192, 170);
    private static final Color LOWER_TEETH_COLOR = new Color(167, 160, 144);
    private static final Color TEETH_OUTLINE_COLOR = new Color(101, 94, 79);
    private static final Stroke TEETH_OUTLINE_STROKE = new BasicStroke(0.32f);

    private final BufferedImage apparition;
    private final Path2D leftEye = new Path2D.Double();
    private final Path2D rightEye = new Path2D.Double();
    private final Path2D mouth = new Path2D.Double();
    private final Path2D upperTeeth = new Path2D.Double();
    private final Path2D lowerTeeth = new Path2D.Double();
    private final Shape leftPupil = new Ellipse2D.Double(-20, -11, 3, 5);
    private final Shape rightPupil = new Ellipse2D.Double(17, -12, 2.5, 4);
    private final Shape leftHaze = new Ellipse2D.Double(-31, -16, 26, 14);
    private final Shape rightHaze = new Ellipse2D.Double(6, -18, 23, 14);

    public SmilerRenderer() {
        this.apparition = loadApparition();
        // Build vector geometry once in canonical coordinates for both room fallback and jumpscare.
        buildEyes();
        buildMouthAndTeeth();
    }

    public void render(Graphics2D target, double x, double y, double scale, float opacity) {
        float clampedOpacity = clamp01(opacity);
        if (clampedOpacity <= 0f) {
            return;
        }
        if (apparition == null) {
            drawFace(target, x, y, scale, clampedOpacity, 1f);
            return;
        }
        Graphics2D g = (Graphics2D) target.create();
        try {
            g.setComposite(AlphaComposite.SrcOver.derive(clampedOpacity));
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            double fit = Math.min(
                    APPARITION_TARGET_WIDTH / apparition.getWidth(),
                    APPARITION_TARGET_HEIGHT / apparition.getHeight()
            ) * scale;
            int width = (int) Math.round(apparition.getWidth() * fit);
            int height = (int) Math.round(apparition.getHeight() * fit);
            g.drawImage(apparition, (int) x - width / 2, (int) y - height / 2, width, height, null);
        } finally {
            g.dispose();
        }
    }

    public void renderJumpscare(Graphics2D g, int width, int height, float progress) {
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, width, height);
        if (progress >= JUMPSCARE_CUTOFF) {
            return;
        }
        double rush = clamp01((progress - 0.13) / 0.38);
        double scale = width / 390.0 + width / 94.0 * rush * rush;
        double shake = Math.sin(progress * 126) * rush * 5;
        float opacity = clamp01(progress * 7f) * clamp01((JUMPSCARE_CUTOFF - progress) * 9f);
        float mouthReveal = clamp01((progress - 0.10f) * 8f);
        drawFace(g, width / 2.0 + shake, height / 2.0 - 16, scale, opacity, mouthReveal);
    }

    private void buildEyes() {
        leftEye.moveTo(-30, -9);
        leftEye.curveTo(-27, -16, -13, -15, -7, -8);
        leftEye.curveTo(-17, -3, -25, -4, -30, -9);
        leftEye.closePath();

        rightEye.moveTo(8, -8);
        rightEye.curveTo(11, -16, 21, -18, 26, -13);
        rightEye.curveTo(23, -7, 16, -5, 8, -8);
        rightEye.closePath();
    }

    private void buildMouthAndTeeth() {
        mouth.moveTo(-36, 1);
        mouth.curveTo(-14, 14, 10, 15, 34, -3);
        mouth.curveTo(29, 18, 16, 28, -4, 27);
        mouth.curveTo(-19, 27, -31, 14, -36, 1);
        mouth.closePath();

        for (int i = 0; i < 12; i++) {
            double x = -32 + i * 5.5;
            double y = 10 - 0.009 * x * x - x * 0.055;
            addTooth(upperTeeth, x, y, 4.4, 4.4 + (i * 7 % 5) * 0.7, i % 3 - 1);
            if (i > 0 && i < 11) {
                addTooth(lowerTeeth, x + 1.4, 25 - 0.017 * x * x, 4.1, -3.5 - (i * 3 % 5) * 0.6, 1 - i % 3);
            }
        }
    }

    private static void addTooth(Path2D teeth, double x, double y, double width, double length, double tilt) {
        teeth.moveTo(x, y);
        teeth.lineTo(x + width, y - 0.5);
        teeth.quadTo(x + width + tilt, y + length, x + tilt + 0.8, y + length);
        teeth.closePath();
    }

    private void drawFace(Graphics2D target, double x, double y, double scale, float opacity, float mouthReveal) {
        if (opacity <= 0f) {
            return;
        }
        Graphics2D g = (Graphics2D) target.create();
        try {
            g.translate(x, y);
            g.scale(scale, scale);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            g.setComposite(AlphaComposite.SrcOver.derive(opacity));
            g.setColor(EYE_HAZE_COLOR);
            g.fill(leftHaze);
            g.fill(rightHaze);
            g.setColor(EYE_COLOR);
            g.fill(leftEye);
            g.fill(rightEye);
            g.setColor(PUPIL_COLOR);
            g.fill(leftPupil);
            g.fill(rightPupil);

            float mouthAlpha = clamp01(opacity * mouthReveal);
            if (mouthAlpha > 0f) {
                g.setComposite(AlphaComposite.SrcOver.derive(mouthAlpha));
                g.setColor(MOUTH_COLOR);
                g.fill(mouth);
                g.clip(mouth);
                g.setColor(UPPER_TEETH_COLOR);
                g.fill(upperTeeth);
                g.setColor(LOWER_TEETH_COLOR);
                g.fill(lowerTeeth);
                g.setColor(TEETH_OUTLINE_COLOR);
                g.setStroke(TEETH_OUTLINE_STROKE);
                g.draw(upperTeeth);
                g.draw(lowerTeeth);
            }
        } finally {
            g.dispose();
        }
    }

    private static BufferedImage loadApparition() {
        BufferedImage source = AssetLoader.loadImage(APPARITION_ASSET);
        return source == null ? null : stripDarkBackground(source);
    }

    private static BufferedImage stripDarkBackground(BufferedImage source) {
        // Crop margins and key out near-black JPEG background so the apparition blends into darkness.
        int left = source.getWidth() / 8;
        int top = source.getHeight() / 4;
        int width = source.getWidth() - 2 * left;
        int height = source.getHeight() - 2 * top;
        BufferedImage cutout = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int rgb = source.getRGB(left + x, top + y);
                int red = (rgb >> 16) & 255;
                int green = (rgb >> 8) & 255;
                int blue = rgb & 255;
                int peak = Math.max(red, Math.max(green, blue));
                if (peak <= BLACK_CUTOFF) {
                    continue;
                }
                int alpha = (peak - BLACK_CUTOFF) * 255 / BRIGHTNESS_RANGE;
                int argb = (alpha << 24)
                        | ((red * 255 / peak) << 16)
                        | ((green * 255 / peak) << 8)
                        | (blue * 255 / peak);
                cutout.setRGB(x, y, argb);
            }
        }
        return cutout;
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
