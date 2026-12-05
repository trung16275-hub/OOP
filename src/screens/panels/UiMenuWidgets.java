package screens.panels;

import audio.SoundEngine;
import audio.SoundId;
import audio.SoundService;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;

/**
 * Shared styled UI widgets, palette constants, volume slider helpers, and Vietnamese
 * control cheat-sheets shared between the main menu and in-game pause overlay.
 */
public final class UiMenuWidgets {
    public static final Color TITLE_CRIMSON = new Color(196, 52, 46);
    public static final Color HOVER_FRAME = new Color(255, 232, 146, 230);
    public static final Color HOVER_WASH = new Color(255, 226, 135, 48);
    public static final Color HOVER_GLOW = new Color(255, 196, 72, 95);
    public static final Color PRESSED_FRAME = new Color(212, 152, 68, 220);
    public static final Color PRESSED_WASH = new Color(0, 0, 0, 72);
    public static final Color BUTTON_FILL = new Color(188, 148, 104);
    public static final Color BUTTON_FILL_HOVER = new Color(214, 174, 122);
    public static final Color BUTTON_FILL_PRESSED = new Color(150, 114, 76);
    public static final Color BUTTON_BORDER_DARK = new Color(78, 54, 38);
    public static final Color BUTTON_BORDER_LIGHT = new Color(224, 186, 138);

    public static final String[] VOLUME_SLIDER_LABELS = {"TỔNG", "NHẠC NỀN", "HIỆU ỨNG"};

    public static final String[][] CONTROL_ROWS = {
            {"WASD / MŨI TÊN", "Di chuyển & ngắm 8 hướng"},
            {"1 - 5 / T", "Chọn vũ khí (Gậy/Súng/Nước)"},
            {"SPACE / R", "Tấn công / Nạp đạn"},
            {"Q / E", "Lướt né (Dash) / Nhặt & Đọc"},
            {"ESC / M", "Tạm dừng / Tắt âm thanh"},
            {"F11 / ALT+ENTER", "Toàn màn hình"}
    };

    private UiMenuWidgets() {
    }

    public static String fullscreenButtonText(boolean isFullscreen) {
        return isFullscreen
                ? "HIỂN THỊ: TOÀN MÀN HÌNH (F11)"
                : "HIỂN THỊ: CỬA SỔ (F11)";
    }

    public static String muteButtonText(boolean isMuted) {
        return isMuted ? "ÂM THANH: ĐANG TẮT (M)" : "ÂM THANH: ĐANG BẬT (M)";
    }

    public static void drawStyledButton(Graphics2D g2, Rectangle r, String text,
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

        Font btnFont = new Font(Font.SANS_SERIF, Font.BOLD, Math.max(12, (int) Math.round(fontSizeBase * uiScale)));
        g2.setFont(btnFont);
        FontMetrics fm = g2.getFontMetrics();
        int tx = r.x + (r.width - fm.stringWidth(text)) / 2;
        int ty = r.y + offsetY + (r.height - 2 - fm.getHeight()) / 2 + fm.getAscent();
        g2.setColor(new Color(20, 14, 10));
        g2.drawString(text, tx, ty);
    }

    public static void drawArtworkButtonHighlight(Graphics2D g2, Rectangle r, boolean isPressed, double caretGapRatio) {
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

    public static void drawModalFrame(Graphics2D g2, Rectangle m, double uiScale, int panelW, int panelH,
                                      String title, String subtitle) {
        g2.setColor(new Color(8, 7, 4, 192));
        g2.fillRect(0, 0, panelW, panelH);

        g2.setColor(new Color(0, 0, 0, 150));
        g2.fillRoundRect(m.x + 6, m.y + 8, m.width, m.height, 14, 14);

        g2.setColor(new Color(28, 24, 17, 246));
        g2.fillRoundRect(m.x, m.y, m.width, m.height, 12, 12);

        g2.setColor(BUTTON_BORDER_DARK);
        g2.setStroke(new BasicStroke(Math.max(3f, (float) (4.0 * uiScale))));
        g2.drawRoundRect(m.x, m.y, m.width, m.height, 12, 12);

        g2.setColor(BUTTON_FILL);
        g2.setStroke(new BasicStroke(Math.max(1.5f, (float) (2.0 * uiScale))));
        g2.drawRoundRect(m.x + 4, m.y + 4, m.width - 8, m.height - 8, 9, 9);

        Font titleFont = new Font(Font.SANS_SERIF, Font.BOLD, Math.max(18, (int) Math.round(25 * uiScale)));
        g2.setFont(titleFont);
        FontMetrics titleFm = g2.getFontMetrics();
        int titleX = m.x + (m.width - titleFm.stringWidth(title)) / 2;
        int titleY = m.y + (int) Math.round((subtitle == null ? 40 : 34) * uiScale);
        g2.setColor(Color.BLACK);
        g2.drawString(title, titleX + 2, titleY + 2);
        g2.setColor(TITLE_CRIMSON);
        g2.drawString(title, titleX, titleY);

        if (subtitle != null && !subtitle.isBlank()) {
            Font subFont = new Font(Font.SANS_SERIF, Font.PLAIN, Math.max(11, (int) Math.round(12 * uiScale)));
            g2.setFont(subFont);
            FontMetrics subFm = g2.getFontMetrics();
            int subX = m.x + (m.width - subFm.stringWidth(subtitle)) / 2;
            int subY = titleY + (int) Math.round(18 * uiScale);
            g2.setColor(new Color(215, 200, 165));
            g2.drawString(subtitle, subX, subY);
        }
    }

    public static int drawSectionHeader(Graphics2D g2, Rectangle m, int dividerY, String title, double uiScale) {
        g2.setColor(new Color(120, 96, 66, 150));
        g2.fillRect(m.x + (int) Math.round(36 * uiScale), dividerY, m.width - (int) Math.round(72 * uiScale), 1);

        Font sectionFont = new Font(Font.SANS_SERIF, Font.BOLD, Math.max(12, (int) Math.round(14 * uiScale)));
        g2.setFont(sectionFont);
        g2.setColor(BUTTON_BORDER_LIGHT);
        int titleX = m.x + (m.width - g2.getFontMetrics().stringWidth(title)) / 2;
        int titleY = dividerY + (int) Math.round(20 * uiScale);
        g2.drawString(title, titleX, titleY);
        return titleY;
    }

    public static void drawVolumeSlider(Graphics2D g2, Rectangle row, Rectangle track, String label,
                                        float value, boolean focused, boolean muted, double uiScale) {
        if (focused) {
            g2.setColor(new Color(255, 226, 135, 28));
            g2.fillRoundRect(row.x - 6, row.y, row.width + 12, row.height, 6, 6);
        }

        Font labelFont = new Font(Font.SANS_SERIF, Font.BOLD, Math.max(11, (int) Math.round(13 * uiScale)));
        g2.setFont(labelFont);
        FontMetrics fm = g2.getFontMetrics();
        int textY = row.y + (row.height - fm.getHeight()) / 2 + fm.getAscent();

        g2.setColor(focused ? HOVER_FRAME : new Color(224, 214, 192));
        g2.drawString(label, row.x, textY);

        int arc = Math.max(4, (int) Math.round(5 * uiScale));
        g2.setColor(new Color(16, 13, 9));
        g2.fillRoundRect(track.x, track.y, track.width, track.height, arc, arc);

        int fillW = Math.round(track.width * Math.max(0f, Math.min(1f, value)));
        if (fillW > 0) {
            g2.setColor(muted ? new Color(110, 96, 82) : (focused ? HOVER_FRAME : BUTTON_FILL));
            g2.fillRoundRect(track.x, track.y, fillW, track.height, arc, arc);
        }

        g2.setColor(focused ? HOVER_FRAME : BUTTON_BORDER_LIGHT);
        g2.setStroke(new BasicStroke(Math.max(1.2f, (float) (1.5 * uiScale))));
        g2.drawRoundRect(track.x, track.y, track.width, track.height, arc, arc);

        int knobW = Math.max(6, (int) Math.round(8 * uiScale));
        int knobH = track.height + Math.max(4, (int) Math.round(6 * uiScale));
        int knobX = track.x + fillW - knobW / 2;
        int knobY = track.y - (knobH - track.height) / 2;
        g2.setColor(muted ? new Color(145, 130, 112) : HOVER_FRAME);
        g2.fillRoundRect(knobX, knobY, knobW, knobH, 3, 3);
        g2.setColor(BUTTON_BORDER_DARK);
        g2.drawRoundRect(knobX, knobY, knobW, knobH, 3, 3);

        String pct = Math.round(value * 100f) + "%";
        g2.setColor(muted ? new Color(150, 138, 120) : (focused ? HOVER_FRAME : BUTTON_BORDER_LIGHT));
        int pctW = fm.stringWidth(pct);
        g2.drawString(pct, row.x + row.width - pctW, textY);
    }

    public static void drawControlsList(Graphics2D g2, Rectangle m, int rowStartY, int rowStep, double uiScale) {
        Font keyFont = new Font(Font.MONOSPACED, Font.BOLD, Math.max(11, (int) Math.round(13 * uiScale)));
        Font descFont = new Font(Font.SANS_SERIF, Font.PLAIN, Math.max(11, (int) Math.round(13 * uiScale)));
        int leftColX = m.x + (int) Math.round(48 * uiScale);
        int rightColX = m.x + m.width - (int) Math.round(48 * uiScale);

        for (int i = 0; i < CONTROL_ROWS.length; i++) {
            int ry = rowStartY + i * rowStep;
            g2.setFont(keyFont);
            g2.setColor(HOVER_FRAME);
            g2.drawString(CONTROL_ROWS[i][0], leftColX, ry);

            g2.setFont(descFont);
            g2.setColor(new Color(224, 214, 192));
            String desc = CONTROL_ROWS[i][1];
            int descW = g2.getFontMetrics().stringWidth(desc);
            g2.drawString(desc, rightColX - descW, ry);
        }
    }

    public static void setVolumeFromMouse(int sliderIdx, Rectangle track, int mouseX) {
        if (track.width <= 0) {
            return;
        }
        float ratio = (float) (mouseX - track.x) / track.width;
        float clamped = Math.max(0f, Math.min(1f, ratio));
        SoundEngine audio = SoundService.get();
        switch (sliderIdx) {
            case 0 -> audio.setMasterVolume(clamped);
            case 1 -> audio.setAmbientVolume(clamped);
            case 2 -> audio.setSfxVolume(clamped);
            default -> {
            }
        }
    }

    public static void nudgeVolume(int sliderIdx, float delta, boolean playSampleClick) {
        SoundEngine audio = SoundService.get();
        switch (sliderIdx) {
            case 0 -> audio.setMasterVolume(audio.getMasterVolume() + delta);
            case 1 -> audio.setAmbientVolume(audio.getAmbientVolume() + delta);
            case 2 -> audio.setSfxVolume(audio.getSfxVolume() + delta);
            default -> {
                return;
            }
        }
        if (playSampleClick && sliderIdx != 1) {
            SoundService.play(SoundId.UI_CLICK);
        }
    }
}
