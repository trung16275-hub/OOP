package screens.panels;

import audio.SoundEngine;
import audio.SoundId;
import audio.SoundService;
import game.MainGame;

import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import javax.swing.*;

public class IntroPanel extends ArtworkMenuPanel {
    private static final String INTRO_IMAGE_PATH = "/introoutro/game_intro_panel.png";
    private static final double REF_IMAGE_WIDTH = 2754.0;
    private static final double REF_IMAGE_HEIGHT = 1536.0;

    private static final double[][] MENU_BUTTON_NORM_BOUNDS = {
            {327.0 / REF_IMAGE_WIDTH, 630.0 / REF_IMAGE_HEIGHT, 637.0 / REF_IMAGE_WIDTH, 177.0 / REF_IMAGE_HEIGHT},   // PLAY
            {327.0 / REF_IMAGE_WIDTH, 839.0 / REF_IMAGE_HEIGHT, 637.0 / REF_IMAGE_WIDTH, 177.0 / REF_IMAGE_HEIGHT},   // OPTIONS
            {326.0 / REF_IMAGE_WIDTH, 1048.0 / REF_IMAGE_HEIGHT, 638.0 / REF_IMAGE_WIDTH, 176.0 / REF_IMAGE_HEIGHT}   // QUIT
    };
    private static final String[] MENU_BUTTON_LABELS = {"PLAY", "OPTIONS", "QUIT"};

    private static final int BTN_PLAY = 0;
    private static final int BTN_OPTIONS = 1;
    private static final int BTN_QUIT = 2;

    private static final String[][] CONTROL_ROWS = {
            {"W A S D / ARROWS", "Move"},
            {"SPACE / R", "Shoot / Reload"},
            {"Q", "Dash"},
            {"T", "Switch Weapon"},
            {"E", "Pick Up / Interact"},
            {"M", "Mute / Unmute Audio"},
            {"F11 / ALT+ENTER", "Toggle Fullscreen"}
    };

    private static final int OPT_FULLSCREEN = 0;
    private static final int OPT_MASTER_VOL = 1;
    private static final int OPT_AMBIENT_VOL = 2;
    private static final int OPT_SFX_VOL = 3;
    private static final int OPT_MUTE = 4;
    private static final int OPT_BACK = 5;
    private static final int OPT_COUNT = 6;
    private static final float VOLUME_STEP = 0.05f;

    private int hoveredMenuIndex = -1;
    private int pressedMenuIndex = -1;
    private int selectedMenuIndex = -1;

    private boolean optionsOpen;
    private int hoveredOptionIndex = -1;   // 0=fullscreen, 1=master, 2=ambient, 3=sfx, 4=mute, 5=back
    private int pressedOptionIndex = -1;
    private int draggingSliderIndex = -1;

    private final Rectangle[] menuButtonBounds = {new Rectangle(), new Rectangle(), new Rectangle()};
    private Rectangle optionsModalBounds = new Rectangle();
    private Rectangle fullscreenButtonBounds = new Rectangle();
    private final Rectangle[] sliderRowBounds = {new Rectangle(), new Rectangle(), new Rectangle()};
    private final Rectangle[] sliderTrackBounds = {new Rectangle(), new Rectangle(), new Rectangle()};
    private Rectangle muteButtonBounds = new Rectangle();
    private Rectangle backButtonBounds = new Rectangle();

    public IntroPanel(MainGame mainFrame) {
        super(mainFrame, INTRO_IMAGE_PATH, REF_IMAGE_WIDTH, REF_IMAGE_HEIGHT);

        installMouseListeners();
        installKeyBindings();
    }

    public void updateFullscreenButtonText() {
        repaint();
    }

    private void installMouseListeners() {
        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                updateHoverState(e.getPoint());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (hoveredMenuIndex != -1 || hoveredOptionIndex != -1) {
                    hoveredMenuIndex = -1;
                    hoveredOptionIndex = -1;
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
                Point p = e.getPoint();

                if (optionsOpen) {
                    int sliderIdx = findSliderAt(p);
                    if (sliderIdx != -1) {
                        draggingSliderIndex = sliderIdx;
                        hoveredOptionIndex = OPT_MASTER_VOL + sliderIdx;
                        applySliderFromMouse(sliderIdx, p.x);
                        repaint();
                        return;
                    }
                    pressedOptionIndex = findOptionButtonAt(p);
                    if (pressedOptionIndex == -1 && !optionsModalBounds.contains(p)) {
                        closeOptions();
                        return;
                    }
                    repaint();
                } else {
                    pressedMenuIndex = findMenuButtonAt(p);
                    if (pressedMenuIndex != -1) {
                        selectedMenuIndex = pressedMenuIndex;
                    }
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) {
                    return;
                }
                updateLayoutBounds(getWidth(), getHeight());
                Point p = e.getPoint();

                if (optionsOpen) {
                    if (draggingSliderIndex != -1) {
                        int releasedSlider = draggingSliderIndex;
                        draggingSliderIndex = -1;
                        if (releasedSlider != 1) {
                            SoundService.play(SoundId.UI_CLICK);
                        }
                        updateHoverState(p);
                        repaint();
                        return;
                    }
                    int released = findOptionButtonAt(p);
                    int pressed = pressedOptionIndex;
                    pressedOptionIndex = -1;
                    if (pressed != -1 && pressed == released) {
                        activateOptionButton(pressed);
                    }
                    updateHoverState(p);
                    repaint();
                } else {
                    int released = findMenuButtonAt(p);
                    int pressed = pressedMenuIndex;
                    pressedMenuIndex = -1;
                    if (pressed != -1 && pressed == released) {
                        activateMenuButton(pressed);
                    }
                    updateHoverState(p);
                    repaint();
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (optionsOpen && draggingSliderIndex != -1) {
                    updateLayoutBounds(getWidth(), getHeight());
                    applySliderFromMouse(draggingSliderIndex, e.getX());
                    repaint();
                    return;
                }
                updateHoverState(e.getPoint());
            }
        };

        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
    }

    private void installKeyBindings() {
        InputMap inputMap = getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = getActionMap();

        bindKey(inputMap, actionMap, KeyEvent.VK_UP, "menuUp", () -> moveSelection(-1));
        bindKey(inputMap, actionMap, KeyEvent.VK_W, "menuUpW", () -> moveSelection(-1));
        bindKey(inputMap, actionMap, KeyEvent.VK_DOWN, "menuDown", () -> moveSelection(1));
        bindKey(inputMap, actionMap, KeyEvent.VK_S, "menuDownS", () -> moveSelection(1));
        bindKey(inputMap, actionMap, KeyEvent.VK_LEFT, "optionLeft", () -> adjustFocusedVolume(-VOLUME_STEP));
        bindKey(inputMap, actionMap, KeyEvent.VK_A, "optionLeftA", () -> adjustFocusedVolume(-VOLUME_STEP));
        bindKey(inputMap, actionMap, KeyEvent.VK_RIGHT, "optionRight", () -> adjustFocusedVolume(VOLUME_STEP));
        bindKey(inputMap, actionMap, KeyEvent.VK_D, "optionRightD", () -> adjustFocusedVolume(VOLUME_STEP));
        bindKey(inputMap, actionMap, KeyEvent.VK_M, "toggleMute", this::toggleAudioMute);
        bindKey(inputMap, actionMap, KeyEvent.VK_ENTER, "menuConfirm", this::confirmSelection);
        bindKey(inputMap, actionMap, KeyEvent.VK_SPACE, "menuConfirmSpace", this::confirmSelection);
        bindKey(inputMap, actionMap, KeyEvent.VK_ESCAPE, "menuEscape", () -> {
            if (optionsOpen) {
                closeOptions();
            }
        });
    }

    private void moveSelection(int delta) {
        if (optionsOpen) {
            if (hoveredOptionIndex < 0) {
                hoveredOptionIndex = delta > 0 ? OPT_FULLSCREEN : OPT_BACK;
            } else {
                hoveredOptionIndex = (hoveredOptionIndex + delta + OPT_COUNT) % OPT_COUNT;
            }
            SoundService.play(SoundId.UI_HOVER);
            repaint();
            return;
        }
        if (selectedMenuIndex == -1) {
            selectedMenuIndex = delta > 0 ? BTN_PLAY : BTN_QUIT;
        } else {
            selectedMenuIndex = (selectedMenuIndex + delta + MENU_BUTTON_LABELS.length) % MENU_BUTTON_LABELS.length;
        }
        hoveredMenuIndex = selectedMenuIndex;
        SoundService.play(SoundId.UI_HOVER);
        repaint();
    }

    private void adjustFocusedVolume(float delta) {
        if (!optionsOpen) {
            return;
        }
        int sliderIdx = hoveredOptionIndex - OPT_MASTER_VOL;
        if (sliderIdx < 0 || sliderIdx > 2) {
            return;
        }
        SoundEngine audio = SoundService.get();
        switch (sliderIdx) {
            case 0 -> audio.setMasterVolume(audio.getMasterVolume() + delta);
            case 1 -> audio.setAmbientVolume(audio.getAmbientVolume() + delta);
            case 2 -> audio.setSfxVolume(audio.getSfxVolume() + delta);
            default -> {
            }
        }
        if (sliderIdx != 1) {
            SoundService.play(SoundId.UI_CLICK);
        }
        repaint();
    }

    private void toggleAudioMute() {
        boolean nowMuted = SoundService.get().toggleMute();
        if (!nowMuted) {
            SoundService.play(SoundId.UI_CLICK);
        }
        repaint();
    }

    private void applySliderFromMouse(int sliderIdx, int mouseX) {
        Rectangle track = sliderTrackBounds[sliderIdx];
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

    private void confirmSelection() {
        if (optionsOpen) {
            int target = hoveredOptionIndex >= 0 ? hoveredOptionIndex : OPT_BACK;
            activateOptionButton(target);
            return;
        }
        int target = selectedMenuIndex >= 0 ? selectedMenuIndex : BTN_PLAY;
        activateMenuButton(target);
    }

    private void activateMenuButton(int index) {
        SoundService.play(SoundId.UI_CLICK);
        switch (index) {
            case BTN_PLAY -> mainFrame.startGame();
            case BTN_OPTIONS -> openOptions();
            case BTN_QUIT -> {
                SoundService.get().close();
                System.exit(0);
            }
            default -> {
            }
        }
    }

    private void activateOptionButton(int index) {
        if (index == OPT_FULLSCREEN) {
            SoundService.play(SoundId.UI_CLICK);
            mainFrame.toggleFullscreen();
            updateFullscreenButtonText();
        } else if (index == OPT_MUTE) {
            toggleAudioMute();
        } else if (index == OPT_BACK) {
            SoundService.play(SoundId.UI_CLICK);
            closeOptions();
        }
    }

    /** Opens the Options modal overlay (also exposed for UI verification). */
    public void openOptions() {
        optionsOpen = true;
        hoveredMenuIndex = -1;
        pressedMenuIndex = -1;
        hoveredOptionIndex = -1;
        pressedOptionIndex = -1;
        draggingSliderIndex = -1;
        setCursor(Cursor.getDefaultCursor());
        repaint();
    }

    private void closeOptions() {
        optionsOpen = false;
        hoveredOptionIndex = -1;
        pressedOptionIndex = -1;
        draggingSliderIndex = -1;
        setCursor(Cursor.getDefaultCursor());
        repaint();
    }

    private void updateHoverState(Point p) {
        updateLayoutBounds(getWidth(), getHeight());
        if (optionsOpen) {
            int nextHover = findOptionButtonAt(p);
            if (nextHover == -1) {
                int sliderIdx = findSliderAt(p);
                if (sliderIdx != -1) {
                    nextHover = OPT_MASTER_VOL + sliderIdx;
                }
            }
            if (nextHover != hoveredOptionIndex) {
                hoveredOptionIndex = nextHover;
                if (nextHover != -1) {
                    SoundService.play(SoundId.UI_HOVER);
                }
                setCursor(nextHover != -1 ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
                repaint();
            }
        } else {
            int nextHover = findMenuButtonAt(p);
            if (nextHover != hoveredMenuIndex) {
                hoveredMenuIndex = nextHover;
                if (nextHover != -1) {
                    selectedMenuIndex = nextHover;
                    SoundService.play(SoundId.UI_HOVER);
                }
                setCursor(nextHover != -1 ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
                repaint();
            }
        }
    }

    private int findMenuButtonAt(Point p) {
        for (int i = 0; i < menuButtonBounds.length; i++) {
            if (menuButtonBounds[i].contains(p)) {
                return i;
            }
        }
        return -1;
    }

    private int findOptionButtonAt(Point p) {
        if (fullscreenButtonBounds.contains(p)) {
            return OPT_FULLSCREEN;
        }
        if (muteButtonBounds.contains(p)) {
            return OPT_MUTE;
        }
        if (backButtonBounds.contains(p)) {
            return OPT_BACK;
        }
        return -1;
    }

    private int findSliderAt(Point p) {
        for (int i = 0; i < sliderRowBounds.length; i++) {
            if (sliderTrackBounds[i].contains(p) || sliderRowBounds[i].contains(p)) {
                return i;
            }
        }
        return -1;
    }

    private void updateLayoutBounds(int panelW, int panelH) {
        if (panelW <= 0 || panelH <= 0) {
            return;
        }

        double uiScale = updateArtworkBounds(panelW, panelH);
        int drawX = imageBounds.x;
        int drawY = imageBounds.y;
        int drawW = imageBounds.width;
        int drawH = imageBounds.height;

        for (int i = 0; i < MENU_BUTTON_NORM_BOUNDS.length; i++) {
            double[] norm = MENU_BUTTON_NORM_BOUNDS[i];
            int bx = drawX + (int) Math.round(norm[0] * drawW);
            int by = drawY + (int) Math.round(norm[1] * drawH);
            int bw = (int) Math.round(norm[2] * drawW);
            int bh = (int) Math.round(norm[3] * drawH);
            menuButtonBounds[i].setBounds(bx, by, bw, bh);
        }

        int modalW = (int) Math.round(560 * uiScale);
        int modalH = (int) Math.round(524 * uiScale);
        int modalX = (panelW - modalW) / 2;
        int modalY = (panelH - modalH) / 2;
        optionsModalBounds.setBounds(modalX, modalY, modalW, modalH);

        int btnW = (int) Math.round(420 * uiScale);
        int btnH = (int) Math.round(38 * uiScale);
        int btnX = modalX + (modalW - btnW) / 2;
        fullscreenButtonBounds.setBounds(btnX, modalY + (int) Math.round(60 * uiScale), btnW, btnH);

        int rowX = modalX + (int) Math.round(48 * uiScale);
        int rowW = modalW - (int) Math.round(96 * uiScale);
        int rowH = (int) Math.round(24 * uiScale);
        int trackX = modalX + (int) Math.round(166 * uiScale);
        int trackW = (int) Math.round(272 * uiScale);
        int trackH = Math.max(10, (int) Math.round(12 * uiScale));
        int firstSliderY = modalY + (int) Math.round(142 * uiScale);
        int sliderStep = (int) Math.round(28 * uiScale);
        for (int i = 0; i < 3; i++) {
            int sy = firstSliderY + i * sliderStep;
            sliderRowBounds[i].setBounds(rowX, sy, rowW, rowH);
            sliderTrackBounds[i].setBounds(trackX, sy + (rowH - trackH) / 2, trackW, trackH);
        }

        int muteW = (int) Math.round(260 * uiScale);
        int muteH = (int) Math.round(34 * uiScale);
        muteButtonBounds.setBounds(
                modalX + (modalW - muteW) / 2,
                firstSliderY + 3 * sliderStep + (int) Math.round(6 * uiScale),
                muteW,
                muteH
        );

        int backW = (int) Math.round(180 * uiScale);
        int backH = (int) Math.round(38 * uiScale);
        backButtonBounds.setBounds(
                modalX + (modalW - backW) / 2,
                modalY + modalH - backH - (int) Math.round(18 * uiScale),
                backW,
                backH
        );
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
                drawArtworkButtonHighlights(g2);
            } else {
                drawFallbackMenu(g2, panelW, panelH);
            }

            if (optionsOpen) {
                drawOptionsOverlay(g2, panelW, panelH);
            }
        } finally {
            g2.dispose();
        }
    }

    private void drawArtworkButtonHighlights(Graphics2D g2) {
        if (optionsOpen) {
            return;
        }

        int activeIndex = hoveredMenuIndex != -1 ? hoveredMenuIndex : selectedMenuIndex;
        if (activeIndex < 0 || activeIndex >= menuButtonBounds.length) {
            return;
        }

        Rectangle r = menuButtonBounds[activeIndex];
        boolean isPressed = (pressedMenuIndex == activeIndex && hoveredMenuIndex == activeIndex);
        drawArtworkButtonHighlight(g2, r, isPressed, 0.20);
    }

    private void drawFallbackMenu(Graphics2D g2, int panelW, int panelH) {
        g2.setColor(new Color(22, 20, 12));
        g2.fillRect(0, 0, panelW, panelH);

        double uiScale = Math.min(panelW / (double) MainGame.WINDOW_WIDTH, panelH / (double) MainGame.WINDOW_HEIGHT);
        Font titleFont = new Font("Monospaced", Font.BOLD, (int) Math.round(48 * uiScale));
        g2.setFont(titleFont);
        String title = "BACKROOMS CRAWLER";
        FontMetrics fm = g2.getFontMetrics();
        int tx = (panelW - fm.stringWidth(title)) / 2;
        int ty = (int) Math.round(150 * uiScale);
        g2.setColor(Color.BLACK);
        g2.drawString(title, tx + 3, ty + 3);
        g2.setColor(TITLE_CRIMSON);
        g2.drawString(title, tx, ty);

        for (int i = 0; i < menuButtonBounds.length; i++) {
            boolean hovered = (hoveredMenuIndex == i || selectedMenuIndex == i);
            boolean pressed = (pressedMenuIndex == i && hoveredMenuIndex == i);
            drawStyledButton(g2, menuButtonBounds[i], MENU_BUTTON_LABELS[i], hovered, pressed, uiScale, 18);
        }
    }

    private void drawOptionsOverlay(Graphics2D g2, int panelW, int panelH) {
        g2.setColor(new Color(8, 7, 4, 192));
        g2.fillRect(0, 0, panelW, panelH);

        double uiScale = Math.min(panelW / (double) MainGame.WINDOW_WIDTH, panelH / (double) MainGame.WINDOW_HEIGHT);
        Rectangle m = optionsModalBounds;

        g2.setColor(new Color(0, 0, 0, 150));
        g2.fillRoundRect(m.x + 6, m.y + 8, m.width, m.height, 14, 14);

        g2.setColor(new Color(28, 24, 17, 246));
        g2.fillRoundRect(m.x, m.y, m.width, m.height, 12, 12);

        // Double pixel-inspired border matching the artwork buttons
        g2.setColor(BUTTON_BORDER_DARK);
        g2.setStroke(new BasicStroke(Math.max(3f, (float) (4.0 * uiScale))));
        g2.drawRoundRect(m.x, m.y, m.width, m.height, 12, 12);

        g2.setColor(BUTTON_FILL);
        g2.setStroke(new BasicStroke(Math.max(1.5f, (float) (2.0 * uiScale))));
        g2.drawRoundRect(m.x + 4, m.y + 4, m.width - 8, m.height - 8, 9, 9);

        Font titleFont = new Font("Monospaced", Font.BOLD, Math.max(18, (int) Math.round(26 * uiScale)));
        g2.setFont(titleFont);
        FontMetrics titleFm = g2.getFontMetrics();
        String title = "OPTIONS";
        int titleX = m.x + (m.width - titleFm.stringWidth(title)) / 2;
        int titleY = m.y + (int) Math.round(42 * uiScale);
        g2.setColor(Color.BLACK);
        g2.drawString(title, titleX + 2, titleY + 2);
        g2.setColor(TITLE_CRIMSON);
        g2.drawString(title, titleX, titleY);

        boolean isFullscreen = mainFrame != null && mainFrame.isFullscreen();
        String fsLabel = isFullscreen
                ? "DISPLAY: FULLSCREEN (F11)"
                : "DISPLAY: WINDOWED (F11)";
        drawStyledButton(
                g2,
                fullscreenButtonBounds,
                fsLabel,
                hoveredOptionIndex == OPT_FULLSCREEN,
                pressedOptionIndex == OPT_FULLSCREEN && hoveredOptionIndex == OPT_FULLSCREEN,
                uiScale,
                18
        );

        // Audio section divider + header
        int audioDividerY = fullscreenButtonBounds.y + fullscreenButtonBounds.height + (int) Math.round(12 * uiScale);
        g2.setColor(new Color(120, 96, 66, 150));
        g2.fillRect(m.x + (int) Math.round(36 * uiScale), audioDividerY, m.width - (int) Math.round(72 * uiScale), 1);

        Font sectionFont = new Font("Monospaced", Font.BOLD, Math.max(12, (int) Math.round(14 * uiScale)));
        g2.setFont(sectionFont);
        g2.setColor(BUTTON_BORDER_LIGHT);
        String audioTitle = "AUDIO";
        int audioTitleX = m.x + (m.width - g2.getFontMetrics().stringWidth(audioTitle)) / 2;
        int audioTitleY = audioDividerY + (int) Math.round(20 * uiScale);
        g2.drawString(audioTitle, audioTitleX, audioTitleY);

        SoundEngine audio = SoundService.get();
        boolean isMuted = audio.isMuted();
        String[] sliderLabels = {"MASTER", "AMBIENT", "SFX"};
        float[] sliderValues = {audio.getMasterVolume(), audio.getAmbientVolume(), audio.getSfxVolume()};
        for (int i = 0; i < 3; i++) {
            boolean focused = hoveredOptionIndex == (OPT_MASTER_VOL + i) || draggingSliderIndex == i;
            drawVolumeSlider(g2, sliderRowBounds[i], sliderTrackBounds[i], sliderLabels[i],
                    sliderValues[i], focused, isMuted, uiScale);
        }

        String muteLabel = isMuted ? "AUDIO: MUTED (M)" : "AUDIO: ON (M)";
        drawStyledButton(
                g2,
                muteButtonBounds,
                muteLabel,
                hoveredOptionIndex == OPT_MUTE,
                pressedOptionIndex == OPT_MUTE && hoveredOptionIndex == OPT_MUTE,
                uiScale,
                18
        );

        // Divider + Controls header
        int dividerY = muteButtonBounds.y + muteButtonBounds.height + (int) Math.round(14 * uiScale);
        g2.setColor(new Color(120, 96, 66, 150));
        g2.fillRect(m.x + (int) Math.round(36 * uiScale), dividerY, m.width - (int) Math.round(72 * uiScale), 1);

        g2.setFont(sectionFont);
        g2.setColor(BUTTON_BORDER_LIGHT);
        String controlsTitle = "CONTROLS";
        int controlsTitleX = m.x + (m.width - g2.getFontMetrics().stringWidth(controlsTitle)) / 2;
        int controlsTitleY = dividerY + (int) Math.round(20 * uiScale);
        g2.drawString(controlsTitle, controlsTitleX, controlsTitleY);

        // Control rows
        Font keyFont = new Font("Monospaced", Font.BOLD, Math.max(11, (int) Math.round(13 * uiScale)));
        Font descFont = new Font("Monospaced", Font.PLAIN, Math.max(11, (int) Math.round(13 * uiScale)));
        int rowStartY = controlsTitleY + (int) Math.round(20 * uiScale);
        int rowStep = Math.max(16, (int) Math.round(20 * uiScale));
        int leftColX = m.x + (int) Math.round(52 * uiScale);
        int rightColX = m.x + m.width - (int) Math.round(52 * uiScale);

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

        drawStyledButton(
                g2,
                backButtonBounds,
                "BACK",
                hoveredOptionIndex == OPT_BACK,
                pressedOptionIndex == OPT_BACK && hoveredOptionIndex == OPT_BACK,
                uiScale,
                18
        );
    }

    private void drawVolumeSlider(Graphics2D g2, Rectangle row, Rectangle track, String label,
                                  float value, boolean focused, boolean muted, double uiScale) {
        if (focused) {
            g2.setColor(new Color(255, 226, 135, 28));
            g2.fillRoundRect(row.x - 6, row.y, row.width + 12, row.height, 6, 6);
        }

        Font labelFont = new Font("Monospaced", Font.BOLD, Math.max(11, (int) Math.round(13 * uiScale)));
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

        // Knob marker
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
}
