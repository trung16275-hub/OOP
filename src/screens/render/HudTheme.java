package screens.render;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared VHS / camcorder telemetry and physical paper note styling primitives.
 * Centralizes cached fonts, restrained colors, and sharp-cornered drawing helpers.
 */
final class HudTheme {
    // Cached OSD & Paper fonts (full Vietnamese diacritic support, zero per-frame allocation)
    static final Font OSD_TITLE = new Font(Font.MONOSPACED, Font.BOLD, 14);
    static final Font OSD_BODY = new Font(Font.MONOSPACED, Font.BOLD, 12);
    static final Font OSD_SMALL = new Font(Font.MONOSPACED, Font.PLAIN, 11);
    static final Font OSD_TINY = new Font(Font.MONOSPACED, Font.BOLD, 10);

    static final Font NOTE_TITLE = new Font(Font.SERIF, Font.BOLD, 21);
    static final Font NOTE_BODY = new Font(Font.SERIF, Font.PLAIN, 16);
    static final Font NOTE_META = new Font(Font.MONOSPACED, Font.BOLD, 11);

    // Camcorder OSD palette
    static final Color OSD_INK = new Color(239, 236, 224);
    static final Color OSD_MUTED = new Color(168, 162, 148);
    static final Color OSD_DIM = new Color(115, 110, 100);
    static final Color OSD_SHADOW = new Color(6, 5, 4, 215);
    static final Color OSD_SCRIM = new Color(10, 10, 9, 138);
    static final Color OSD_SCRIM_LIGHT = new Color(10, 10, 9, 115);
    static final Color OSD_SCRIM_DARK = new Color(8, 8, 7, 178);
    static final Color OSD_BRACKET = new Color(235, 228, 206, 150);
    static final Color OSD_BRACKET_FAINT = new Color(235, 228, 206, 58);
    static final Color OSD_TRACK = new Color(28, 26, 22, 200);
    static final Color OSD_TRACK_BORDER = new Color(88, 82, 70, 165);
    static final Color OSD_AMBER = new Color(226, 180, 89);
    static final Color OSD_DANGER = new Color(217, 66, 56);
    static final Color OSD_DANGER_SOFT = new Color(217, 66, 56, 180);
    static final Color OSD_ARMOR = new Color(139, 161, 123);
    static final Color OSD_STEEL = new Color(106, 122, 132);
    static final Color OSD_TOXIN_LOW = new Color(166, 184, 78);
    static final Color OSD_TOXIN_MID = new Color(217, 143, 52);
    static final Color OSD_TOXIN_HIGH = new Color(217, 66, 56);
    static final Color OSD_LAB = new Color(138, 192, 204);
    static final Color OSD_BUFF = new Color(224, 132, 152);

    // Physical Paper & Manila Dossier palette
    static final Color PAPER_TOP = new Color(230, 219, 194);
    static final Color PAPER_BOTTOM = new Color(214, 199, 163);
    static final Color PAPER_EDGE = new Color(172, 156, 122);
    static final Color PAPER_FOLD = new Color(192, 177, 142);
    static final Color PAPER_RULE = new Color(116, 104, 82, 52);
    static final Color PAPER_INK = new Color(35, 30, 24);
    static final Color PAPER_INK_MUTED = new Color(96, 86, 70);
    static final Color PAPER_STAMP = new Color(140, 45, 39);

    static final Color MANILA_TOP = new Color(219, 199, 160);
    static final Color MANILA_BOTTOM = new Color(203, 178, 133);
    static final Color MANILA_TAB = new Color(207, 184, 140);
    static final Color MANILA_EDGE = new Color(148, 126, 88);

    private HudTheme() {}

    /** Draws four crisp 1px viewfinder corner brackets. */
    static void drawCornerBrackets(Graphics2D g2, int x, int y, int w, int h, int arm, Color color) {
        if (w <= 0 || h <= 0 || arm <= 0) {
            return;
        }
        int a = Math.min(arm, Math.min(w, h) / 2);
        g2.setColor(color);
        // Top-left
        g2.fillRect(x, y, a, 1);
        g2.fillRect(x, y, 1, a);
        // Top-right
        g2.fillRect(x + w - a, y, a, 1);
        g2.fillRect(x + w - 1, y, 1, a);
        // Bottom-left
        g2.fillRect(x, y + h - 1, a, 1);
        g2.fillRect(x, y + h - a, 1, a);
        // Bottom-right
        g2.fillRect(x + w - a, y + h - 1, a, 1);
        g2.fillRect(x + w - 1, y + h - a, 1, a);
    }

    /** Draws left and right vertical side brackets with inward top/bottom ticks. */
    static void drawSideBrackets(Graphics2D g2, int x, int y, int w, int h, int tick, Color color) {
        if (w <= 0 || h <= 0) {
            return;
        }
        int t = Math.max(1, Math.min(tick, w / 3));
        g2.setColor(color);
        // Left bracket [
        g2.fillRect(x, y, 1, h);
        g2.fillRect(x, y, t, 1);
        g2.fillRect(x, y + h - 1, t, 1);
        // Right bracket ]
        g2.fillRect(x + w - 1, y, 1, h);
        g2.fillRect(x + w - t, y, t, 1);
        g2.fillRect(x + w - t, y + h - 1, t, 1);
    }

    /** Draws crisp 1px drop-shadowed OSD text. */
    static void drawOsdText(Graphics2D g2, String text, int x, int y, Color color) {
        if (text == null || text.isEmpty()) {
            return;
        }
        g2.setColor(OSD_SHADOW);
        g2.drawString(text, x + 1, y + 1);
        g2.setColor(color);
        g2.drawString(text, x, y);
    }

    /**
     * Draws a sharp-edged tactile keycap badge and returns its rendered width.
     * Highlighted keycaps use amber fill with dark ink; non-highlighted use dark fill with crisp border.
     */
    static int drawKeycap(Graphics2D g2, String key, int x, int y, int height, boolean highlighted) {
        Font prevFont = g2.getFont();
        g2.setFont(OSD_TINY);
        FontMetrics fm = g2.getFontMetrics();
        int padX = 5;
        int width = Math.max(height, fm.stringWidth(key) + padX * 2);

        if (highlighted) {
            g2.setColor(OSD_AMBER);
            g2.fillRect(x, y, width, height);
            g2.setColor(new Color(255, 236, 178, 190));
            g2.drawRect(x, y, width - 1, height - 1);
            g2.setColor(PAPER_INK);
        } else {
            g2.setColor(new Color(22, 20, 18, 220));
            g2.fillRect(x, y, width, height);
            g2.setColor(OSD_MUTED);
            g2.drawRect(x, y, width - 1, height - 1);
            g2.setColor(OSD_INK);
        }

        Rectangle2D vb = OSD_TINY.createGlyphVector(g2.getFontRenderContext(), key).getVisualBounds();
        int textX;
        int textY;
        if (!vb.isEmpty()) {
            textX = (int) Math.round(x + (width - vb.getWidth()) / 2.0 - vb.getX());
            textY = (int) Math.round(y + (height - vb.getHeight()) / 2.0 - vb.getY());
        } else {
            textX = x + (width - fm.stringWidth(key)) / 2;
            textY = y + (height - fm.getHeight()) / 2 + fm.getAscent();
        }
        g2.drawString(key, textX, textY);
        g2.setFont(prevFont);
        return width;
    }

    /** Draws a sharp-cornered segmented bar with subtle 1px notch dividers and 1px outer frame. */
    static void drawSegmentedBar(Graphics2D g2, int x, int y, int w, int h,
                                 double ratio, Color fill, Color track, int segments) {
        double clamped = Math.max(0.0, Math.min(1.0, ratio));
        g2.setColor(track);
        g2.fillRect(x, y, w, h);

        int fillW = (int) Math.round(w * clamped);
        if (fillW > 0) {
            g2.setColor(fill);
            g2.fillRect(x, y, fillW, h);
        }

        if (segments > 1 && w > segments * 2) {
            g2.setColor(new Color(8, 8, 7, 175));
            for (int i = 1; i < segments; i++) {
                int sx = x + Math.round((float) (w * i) / segments);
                if (sx > x && sx < x + w - 1) {
                    g2.fillRect(sx, y + 1, 1, Math.max(1, h - 2));
                }
            }
        }

        g2.setColor(OSD_TRACK_BORDER);
        g2.drawRect(x, y, w - 1, h - 1);
    }

    /** Draws a pixel-art sprite centered and aspect-fit inside (x, y, maxW, maxH) with nearest-neighbor scaling. */
    static void drawPixelSpriteFit(Graphics2D g2, BufferedImage img, int x, int y, int maxW, int maxH, float alpha) {
        if (img == null || maxW <= 0 || maxH <= 0 || alpha <= 0f) {
            return;
        }
        double scale = Math.min((double) maxW / img.getWidth(), (double) maxH / img.getHeight());
        int drawW = Math.max(1, (int) Math.round(img.getWidth() * scale));
        int drawH = Math.max(1, (int) Math.round(img.getHeight() * scale));
        int drawX = x + (maxW - drawW) / 2;
        int drawY = y + (maxH - drawH) / 2;

        Graphics2D sub = (Graphics2D) g2.create();
        try {
            sub.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            if (alpha < 1f) {
                Composite old = sub.getComposite();
                if (old instanceof AlphaComposite ac) {
                    sub.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                            Math.max(0f, Math.min(1f, ac.getAlpha() * alpha))));
                } else {
                    sub.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                            Math.max(0f, Math.min(1f, alpha))));
                }
            }
            sub.drawImage(img, drawX, drawY, drawW, drawH, null);
        } finally {
            sub.dispose();
        }
    }

    /** Word-wraps text to maxWidth while preserving explicit line breaks. */
    static List<String> wrapLines(FontMetrics fm, String text, int maxWidth) {
        List<String> result = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return result;
        }
        String[] paragraphs = text.split("\\R", -1);
        for (String paragraph : paragraphs) {
            if (paragraph.isEmpty()) {
                result.add("");
                continue;
            }
            String[] words = paragraph.trim().split("\\s+");
            StringBuilder current = new StringBuilder();
            for (String word : words) {
                if (word.isEmpty()) {
                    continue;
                }
                if (current.isEmpty()) {
                    if (fm.stringWidth(word) <= maxWidth) {
                        current.append(word);
                    } else {
                        splitLongWord(fm, word, maxWidth, result, current);
                    }
                } else {
                    String candidate = current + " " + word;
                    if (fm.stringWidth(candidate) <= maxWidth) {
                        current.append(' ').append(word);
                    } else {
                        result.add(current.toString());
                        current.setLength(0);
                        if (fm.stringWidth(word) <= maxWidth) {
                            current.append(word);
                        } else {
                            splitLongWord(fm, word, maxWidth, result, current);
                        }
                    }
                }
            }
            if (!current.isEmpty()) {
                result.add(current.toString());
            }
        }
        return result;
    }

    private static void splitLongWord(FontMetrics fm, String word, int maxWidth,
                                      List<String> result, StringBuilder current) {
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if (!current.isEmpty() && fm.stringWidth(current.toString() + c) > maxWidth) {
                result.add(current.toString());
                current.setLength(0);
            }
            current.append(c);
        }
    }
}
