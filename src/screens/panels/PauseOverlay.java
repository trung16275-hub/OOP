package screens.panels;

import audio.SoundId;
import audio.SoundService;
import game.GameSession;
import game.MainGame;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;

/** Menu shown when gameplay is paused. */
public final class PauseOverlay {
    private enum Action {
        EXIT, RESUME
    }

    private final GameSession session;
    private final Runnable onReturnToMenu;
    private final Rectangle modalBounds = new Rectangle(
            (MainGame.WINDOW_WIDTH - 360) / 2, (MainGame.WINDOW_HEIGHT - 124) / 2, 360, 124);
    private final Rectangle exitBounds = new Rectangle(modalBounds.x + 29, modalBounds.y + 64, 144, 36);
    private final Rectangle resumeBounds = new Rectangle(modalBounds.x + 187, modalBounds.y + 64, 144, 36);

    private Action focused = Action.RESUME;
    private Action pressed;

    public PauseOverlay(GameSession session, Runnable onReturnToMenu) {
        this.session = session;
        this.onReturnToMenu = onReturnToMenu;
    }

    public void resetInteraction() {
        focused = Action.RESUME;
        pressed = null;
    }

    public void render(Graphics2D g2) {
        UiMenuWidgets.drawModalFrame(g2, modalBounds, 1.0,
                MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, "Tạm dừng", null);
        UiMenuWidgets.drawStyledButton(g2, exitBounds, "Thoát", focused == Action.EXIT,
                pressed == Action.EXIT && focused == Action.EXIT, 1.0, 15);
        UiMenuWidgets.drawStyledButton(g2, resumeBounds, "Chơi tiếp", focused == Action.RESUME,
                pressed == Action.RESUME && focused == Action.RESUME, 1.0, 15);
    }

    public boolean onMouseMoved(Point point) {
        Action hit = findAction(point);
        if (hit != focused && hit != null) {
            SoundService.play(SoundId.UI_HOVER);
        }
        focused = hit;
        return hit != null;
    }

    public void onMousePressed(Point point) {
        pressed = findAction(point);
        focused = pressed;
    }

    public void onMouseReleased(Point point) {
        Action released = findAction(point);
        Action clicked = pressed;
        pressed = null;
        if (clicked != null && clicked == released) {
            activate(clicked);
        } else {
            onMouseMoved(point);
        }
    }

    public boolean handleKeyPressed(int keyCode) {
        switch (keyCode) {
            case KeyEvent.VK_UP, KeyEvent.VK_W, KeyEvent.VK_LEFT, KeyEvent.VK_A,
                    KeyEvent.VK_DOWN, KeyEvent.VK_S, KeyEvent.VK_RIGHT, KeyEvent.VK_D -> {
                focused = focused == Action.RESUME ? Action.EXIT : Action.RESUME;
                SoundService.play(SoundId.UI_HOVER);
                return true;
            }
            case KeyEvent.VK_ENTER, KeyEvent.VK_SPACE -> {
                activate(focused == null ? Action.RESUME : focused);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private void activate(Action action) {
        SoundService.play(SoundId.UI_CLICK);
        resetInteraction();
        if (action == Action.RESUME) {
            session.setPaused(false);
        } else {
            onReturnToMenu.run();
        }
    }

    private Action findAction(Point point) {
        if (point != null && exitBounds.contains(point)) return Action.EXIT;
        if (point != null && resumeBounds.contains(point)) return Action.RESUME;
        return null;
    }
}
