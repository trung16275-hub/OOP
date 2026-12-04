package screens;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

public final class SmilerRenderer {
    private final BufferedImage apparition = loadApparition();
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
        // Vẽ ở hệ tọa độ chuẩn một lần, rồi dùng chung cho phòng tối và jumpscare.
        leftEye.moveTo(-30, -9);
        leftEye.curveTo(-27, -16, -13, -15, -7, -8);
        leftEye.curveTo(-17, -3, -25, -4, -30, -9);
        leftEye.closePath();
        rightEye.moveTo(8, -8);
        rightEye.curveTo(11, -16, 21, -18, 26, -13);
        rightEye.curveTo(23, -7, 16, -5, 8, -8);
        rightEye.closePath();

        mouth.moveTo(-36, 1);
        mouth.curveTo(-14, 14, 10, 15, 34, -3);
        mouth.curveTo(29, 18, 16, 28, -4, 27);
        mouth.curveTo(-19, 27, -31, 14, -36, 1);
        mouth.closePath();
        for (int i = 0; i < 12; i++) {
            double x = -32 + i * 5.5;
            double y = 10 - 0.009 * x * x - x * 0.055;
            tooth(upperTeeth, x, y, 4.4, 4.4 + (i * 7 % 5) * 0.7, i % 3 - 1);
            if (i > 0 && i < 11) {
                tooth(lowerTeeth, x + 1.4, 25 - 0.017 * x * x, 4.1, -3.5 - (i * 3 % 5) * 0.6, 1 - i % 3);
            }
        }
    }

    private void tooth(Path2D teeth, double x, double y, double width, double length, double tilt) {
        teeth.moveTo(x, y);
        teeth.lineTo(x + width, y - 0.5);
        teeth.quadTo(x + width + tilt, y + length, x + tilt + 0.8, y + length);
        teeth.closePath();
    }

    public void render(Graphics2D target, double x, double y, double scale, float opacity) {
        if (apparition == null) {
            drawFace(target, x, y, scale, opacity, 1);
            return;
        }
        Graphics2D g = (Graphics2D) target.create();
        g.setComposite(AlphaComposite.SrcOver.derive(opacity));
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double fit = Math.min(70.0 / apparition.getWidth(), 46.0 / apparition.getHeight()) * scale;
        int width = (int) Math.round(apparition.getWidth() * fit);
        int height = (int) Math.round(apparition.getHeight() * fit);
        g.drawImage(apparition, (int) x - width / 2, (int) y - height / 2, width, height, null);
        g.dispose();
    }

    private BufferedImage loadApparition() {
        BufferedImage source = AssetLoader.loadImage("/floor1/smiler_dark.jpg");
        if (source == null) return null;
        // Bỏ viền đen của JPG trong bộ nhớ để ảnh hòa vào phòng tối.
        int left = source.getWidth() / 8;
        int top = source.getHeight() / 4;
        int width = source.getWidth() - 2 * left;
        int height = source.getHeight() - 2 * top;
        BufferedImage cutout = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int rgb = source.getRGB(left + x, top + y);
                int red = rgb >> 16 & 255, green = rgb >> 8 & 255, blue = rgb & 255;
                int peak = Math.max(red, Math.max(green, blue));
                if (peak <= 24) continue;
                int alpha = (peak - 24) * 255 / 231;
                cutout.setRGB(x, y, (alpha << 24) | ((red * 255 / peak) << 16)
                        | ((green * 255 / peak) << 8) | (blue * 255 / peak));
            }
        }
        return cutout;
    }

    private void drawFace(Graphics2D target, double x, double y, double scale, float opacity, float mouthReveal) {
        if (opacity <= 0f) return;
        Graphics2D g = (Graphics2D) target.create();
        g.translate(x, y);
        g.scale(scale, scale);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setComposite(AlphaComposite.SrcOver.derive(opacity));
        g.setColor(new Color(175, 172, 148, 17));
        g.fill(leftHaze);
        g.fill(rightHaze);
        g.setColor(new Color(217, 212, 192));
        g.fill(leftEye);
        g.fill(rightEye);
        g.setColor(new Color(21, 20, 17));
        g.fill(leftPupil);
        g.fill(rightPupil);
        g.setComposite(AlphaComposite.SrcOver.derive(opacity * mouthReveal));
        g.setColor(new Color(10, 8, 7));
        g.fill(mouth);
        g.clip(mouth);
        g.setColor(new Color(201, 192, 170));
        g.fill(upperTeeth);
        g.setColor(new Color(167, 160, 144));
        g.fill(lowerTeeth);
        g.setColor(new Color(101, 94, 79));
        g.setStroke(new BasicStroke(0.32f));
        g.draw(upperTeeth);
        g.draw(lowerTeeth);
        g.dispose();
    }

    public void renderJumpscare(Graphics2D g, int width, int height, float progress) {
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, width, height);
        if (progress >= 0.86f) return;
        double rush = Math.min(1, Math.max(0, (progress - 0.13) / 0.38));
        double scale = width / 390.0 + width / 94.0 * rush * rush;
        double shake = Math.sin(progress * 126) * rush * 5;
        float opacity = Math.min(1f, progress * 7f) * Math.min(1f, (0.86f - progress) * 9);
        float mouthReveal = Math.max(0f, Math.min(1f, (progress - 0.10f) * 8f));
        drawFace(g, width / 2.0 + shake, height / 2.0 - 16, scale, opacity, mouthReveal);
    }
}
