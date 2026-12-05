package screens.panels;

import audio.SoundEngine;
import audio.SoundId;
import audio.SoundService;
import game.GamePreferences;
import game.GameSession;
import game.MainGame;
import map.WorldMap;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;

/**
 * Interactive Vietnamese in-game pause menu rendered in logical {@code 1024x576}
 * space when gameplay is paused with {@code ESC}.
 */
public final class PauseOverlay {
    private static final int ACT_RESUME = 0;
    private static final int ACT_FULLSCREEN = 1;
    private static final int ACT_MASTER_VOL = 2;
    private static final int ACT_AMBIENT_VOL = 3;
    private static final int ACT_SFX_VOL = 4;
    private static final int ACT_MUTE = 5;
    private static final int ACT_RESTART = 6;
    private static final int ACT_MAIN_MENU = 7;
    private static final int ACT_COUNT = 8;
    private static final float VOLUME_STEP = 0.05f;

    private final MainGame mainFrame;
    private final GameSession session;
    private final Runnable onRestart;
    private final Runnable onReturnToMenu;

    private final Rectangle modalBounds = new Rectangle();
    private final Rectangle resumeButtonBounds = new Rectangle();
    private final Rectangle fullscreenButtonBounds = new Rectangle();
    private final Rectangle[] sliderRowBounds = {new Rectangle(), new Rectangle(), new Rectangle()};
    private final Rectangle[] sliderTrackBounds = {new Rectangle(), new Rectangle(), new Rectangle()};
    private final Rectangle muteButtonBounds = new Rectangle();
    private final Rectangle restartButtonBounds = new Rectangle();
    private final Rectangle menuButtonBounds = new Rectangle();

    private int focusedIndex = ACT_RESUME;
    private int pressedIndex = -1;
    private int draggingSliderIndex = -1;

    public PauseOverlay(MainGame mainFrame, GameSession session,
                        Runnable onRestart, Runnable onReturnToMenu) {
        this.mainFrame = mainFrame;
        this.session = session;
        this.onRestart = onRestart;
        this.onReturnToMenu = onReturnToMenu;
        computeLayout();
    }

    public void resetInteraction() {
        focusedIndex = ACT_RESUME;
        pressedIndex = -1;
        draggingSliderIndex = -1;
    }

    public boolean isDraggingSlider() {
        return draggingSliderIndex != -1;
    }

    public void render(Graphics2D g2) {
        computeLayout();
        WorldMap worldMap = session.getWorldMap();
        String floorSubtitle = worldMap != null ? worldMap.getTheme().getFloorName() : null;

        UiMenuWidgets.drawModalFrame(g2, modalBounds, 1.0,
                MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, "TẠM DỪNG", floorSubtitle);

        boolean pressedResume = pressedIndex == ACT_RESUME && focusedIndex == ACT_RESUME;
        UiMenuWidgets.drawStyledButton(g2, resumeButtonBounds, "TIẾP TỤC (ESC)",
                focusedIndex == ACT_RESUME, pressedResume, 1.0, 15);

        boolean isFullscreen = mainFrame != null && mainFrame.isFullscreen();
        boolean pressedFs = pressedIndex == ACT_FULLSCREEN && focusedIndex == ACT_FULLSCREEN;
        UiMenuWidgets.drawStyledButton(g2, fullscreenButtonBounds, UiMenuWidgets.fullscreenButtonText(isFullscreen),
                focusedIndex == ACT_FULLSCREEN, pressedFs, 1.0, 14);

        int audioDividerY = fullscreenButtonBounds.y + fullscreenButtonBounds.height + 10;
        UiMenuWidgets.drawSectionHeader(g2, modalBounds, audioDividerY, "ÂM THANH", 1.0);

        SoundEngine audio = SoundService.get();
        boolean isMuted = audio.isMuted();
        float[] values = {audio.getMasterVolume(), audio.getAmbientVolume(), audio.getSfxVolume()};
        for (int i = 0; i < 3; i++) {
            boolean focused = focusedIndex == (ACT_MASTER_VOL + i) || draggingSliderIndex == i;
            UiMenuWidgets.drawVolumeSlider(g2, sliderRowBounds[i], sliderTrackBounds[i],
                    UiMenuWidgets.VOLUME_SLIDER_LABELS[i], values[i], focused, isMuted, 1.0);
        }

        boolean pressedMute = pressedIndex == ACT_MUTE && focusedIndex == ACT_MUTE;
        UiMenuWidgets.drawStyledButton(g2, muteButtonBounds, UiMenuWidgets.muteButtonText(isMuted),
                focusedIndex == ACT_MUTE, pressedMute, 1.0, 14);

        int controlsDividerY = muteButtonBounds.y + muteButtonBounds.height + 10;
        int controlsTitleY = UiMenuWidgets.drawSectionHeader(g2, modalBounds, controlsDividerY, "ĐIỀU KHIỂN", 1.0);
        UiMenuWidgets.drawControlsList(g2, modalBounds, controlsTitleY + 18, 17, 0.94);

        boolean pressedRestart = pressedIndex == ACT_RESTART && focusedIndex == ACT_RESTART;
        UiMenuWidgets.drawStyledButton(g2, restartButtonBounds, "CHƠI LẠI",
                focusedIndex == ACT_RESTART, pressedRestart, 1.0, 14);

        boolean pressedMenu = pressedIndex == ACT_MAIN_MENU && focusedIndex == ACT_MAIN_MENU;
        UiMenuWidgets.drawStyledButton(g2, menuButtonBounds, "MÀN HÌNH CHÍNH",
                focusedIndex == ACT_MAIN_MENU, pressedMenu, 1.0, 14);
    }

    public boolean onMouseMoved(Point logicalPoint) {
        if (logicalPoint == null) {
            return false;
        }
        int nextHover = findInteractiveAt(logicalPoint);
        if (nextHover != focusedIndex) {
            focusedIndex = nextHover;
            if (nextHover != -1) {
                SoundService.play(SoundId.UI_HOVER);
            }
        }
        return nextHover != -1;
    }

    public void onMousePressed(Point logicalPoint) {
        if (logicalPoint == null) {
            return;
        }
        int sliderIdx = findSliderAt(logicalPoint);
        if (sliderIdx != -1) {
            draggingSliderIndex = sliderIdx;
            focusedIndex = ACT_MASTER_VOL + sliderIdx;
            UiMenuWidgets.setVolumeFromMouse(sliderIdx, sliderTrackBounds[sliderIdx], logicalPoint.x);
            return;
        }
        int hit = findButtonAt(logicalPoint);
        pressedIndex = hit;
        if (hit != -1) {
            focusedIndex = hit;
        }
    }

    public void onMouseDragged(Point logicalPoint) {
        if (logicalPoint == null) {
            return;
        }
        if (draggingSliderIndex != -1) {
            UiMenuWidgets.setVolumeFromMouse(draggingSliderIndex, sliderTrackBounds[draggingSliderIndex], logicalPoint.x);
            return;
        }
        onMouseMoved(logicalPoint);
    }

    public void onMouseReleased(Point logicalPoint) {
        if (draggingSliderIndex != -1) {
            int releasedSlider = draggingSliderIndex;
            draggingSliderIndex = -1;
            GamePreferences.saveAudioSettings();
            if (releasedSlider != 1) {
                SoundService.play(SoundId.UI_CLICK);
            }
            onMouseMoved(logicalPoint);
            return;
        }
        int released = logicalPoint != null ? findButtonAt(logicalPoint) : -1;
        int pressed = pressedIndex;
        pressedIndex = -1;
        if (pressed != -1 && pressed == released) {
            activateAction(pressed);
        }
        onMouseMoved(logicalPoint);
    }

    public boolean handleKeyPressed(int keyCode) {
        switch (keyCode) {
            case KeyEvent.VK_UP, KeyEvent.VK_W -> {
                moveFocus(-1);
                return true;
            }
            case KeyEvent.VK_DOWN, KeyEvent.VK_S -> {
                moveFocus(1);
                return true;
            }
            case KeyEvent.VK_LEFT, KeyEvent.VK_A -> {
                handleHorizontal(-1);
                return true;
            }
            case KeyEvent.VK_RIGHT, KeyEvent.VK_D -> {
                handleHorizontal(1);
                return true;
            }
            case KeyEvent.VK_ENTER, KeyEvent.VK_SPACE -> {
                int target = focusedIndex >= 0 ? focusedIndex : ACT_RESUME;
                activateAction(target);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private void moveFocus(int delta) {
        if (focusedIndex < 0) {
            focusedIndex = ACT_RESUME;
        } else {
            focusedIndex = (focusedIndex + delta + ACT_COUNT) % ACT_COUNT;
        }
        SoundService.play(SoundId.UI_HOVER);
    }

    private void handleHorizontal(int dir) {
        int sliderIdx = focusedIndex - ACT_MASTER_VOL;
        if (sliderIdx >= 0 && sliderIdx < 3) {
            UiMenuWidgets.nudgeVolume(sliderIdx, dir * VOLUME_STEP, true);
            GamePreferences.saveAudioSettings();
            return;
        }
        if (focusedIndex == ACT_RESTART || focusedIndex == ACT_MAIN_MENU) {
            focusedIndex = focusedIndex == ACT_RESTART ? ACT_MAIN_MENU : ACT_RESTART;
            SoundService.play(SoundId.UI_HOVER);
        }
    }

    private void activateAction(int index) {
        switch (index) {
            case ACT_RESUME -> {
                SoundService.play(SoundId.UI_CLICK);
                session.setPaused(false);
                resetInteraction();
            }
            case ACT_FULLSCREEN -> {
                SoundService.play(SoundId.UI_CLICK);
                if (mainFrame != null) {
                    mainFrame.toggleFullscreen();
                }
            }
            case ACT_MUTE -> {
                boolean muted = SoundService.get().toggleMute();
                GamePreferences.saveAudioSettings();
                if (!muted) {
                    SoundService.play(SoundId.UI_CLICK);
                }
            }
            case ACT_RESTART -> {
                SoundService.play(SoundId.UI_CLICK);
                resetInteraction();
                if (onRestart != null) {
                    onRestart.run();
                }
            }
            case ACT_MAIN_MENU -> {
                SoundService.play(SoundId.UI_CLICK);
                resetInteraction();
                if (onReturnToMenu != null) {
                    onReturnToMenu.run();
                }
            }
            default -> {
            }
        }
    }

    private int findInteractiveAt(Point p) {
        int btn = findButtonAt(p);
        if (btn != -1) {
            return btn;
        }
        int sliderIdx = findSliderAt(p);
        return sliderIdx != -1 ? ACT_MASTER_VOL + sliderIdx : -1;
    }

    private int findButtonAt(Point p) {
        if (resumeButtonBounds.contains(p)) return ACT_RESUME;
        if (fullscreenButtonBounds.contains(p)) return ACT_FULLSCREEN;
        if (muteButtonBounds.contains(p)) return ACT_MUTE;
        if (restartButtonBounds.contains(p)) return ACT_RESTART;
        if (menuButtonBounds.contains(p)) return ACT_MAIN_MENU;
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

    private void computeLayout() {
        int modalW = 540;
        int modalH = 516;
        int modalX = (MainGame.WINDOW_WIDTH - modalW) / 2;
        int modalY = (MainGame.WINDOW_HEIGHT - modalH) / 2;
        modalBounds.setBounds(modalX, modalY, modalW, modalH);

        int topBtnW = 204;
        int btnH = 34;
        int topGap = 12;
        int topStartX = modalX + (modalW - (topBtnW * 2 + topGap)) / 2;
        int topY = modalY + 62;
        resumeButtonBounds.setBounds(topStartX, topY, topBtnW, btnH);
        fullscreenButtonBounds.setBounds(topStartX + topBtnW + topGap, topY, topBtnW, btnH);

        int rowX = modalX + 46;
        int rowW = modalW - 92;
        int rowH = 22;
        int trackX = modalX + 162;
        int trackW = 266;
        int trackH = 11;
        int firstSliderY = modalY + 134;
        int sliderStep = 26;
        for (int i = 0; i < 3; i++) {
            int sy = firstSliderY + i * sliderStep;
            sliderRowBounds[i].setBounds(rowX, sy, rowW, rowH);
            sliderTrackBounds[i].setBounds(trackX, sy + (rowH - trackH) / 2, trackW, trackH);
        }

        int muteW = 248;
        muteButtonBounds.setBounds(modalX + (modalW - muteW) / 2, firstSliderY + 3 * sliderStep + 6, muteW, 30);

        int bottomBtnW = 204;
        int bottomGap = 14;
        int bottomStartX = modalX + (modalW - (bottomBtnW * 2 + bottomGap)) / 2;
        int bottomY = modalY + modalH - 36 - 16;
        restartButtonBounds.setBounds(bottomStartX, bottomY, bottomBtnW, 36);
        menuButtonBounds.setBounds(bottomStartX + bottomBtnW + bottomGap, bottomY, bottomBtnW, 36);
    }
}
