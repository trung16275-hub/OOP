package screens.input;

import game.GameInput;

import java.awt.event.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class KeyHandler implements KeyListener, GameInput {
    public volatile boolean upPressed, downPressed, rightPressed, leftPressed;
    public volatile boolean spacePressed;

    private boolean wDown, upArrowDown;
    private boolean sDown, downArrowDown;
    private boolean aDown, leftArrowDown;
    private boolean dDown, rightArrowDown;

    private boolean dashDown;
    private boolean weaponSwitchDown;
    private boolean reloadDown;
    private boolean pickupDown;
    private boolean muteDown;
    private boolean spaceDown;

    private final AtomicBoolean dashPressed = new AtomicBoolean();
    private final AtomicBoolean weaponSwitchPressed = new AtomicBoolean();
    private final AtomicBoolean reloadPressed = new AtomicBoolean();
    private final AtomicBoolean pickupPressed = new AtomicBoolean();
    private final AtomicBoolean closeNotePressed = new AtomicBoolean();
    private final AtomicBoolean mutePressed = new AtomicBoolean();
    private final AtomicBoolean struggleSpacePressed = new AtomicBoolean();

    @Override
    public boolean isUpPressed() {
        return upPressed;
    }

    @Override
    public boolean isDownPressed() {
        return downPressed;
    }

    @Override
    public boolean isLeftPressed() {
        return leftPressed;
    }

    @Override
    public boolean isRightPressed() {
        return rightPressed;
    }

    @Override
    public boolean isAttackPressed() {
        return spacePressed;
    }

    @Override
    public boolean consumeMutePress() {
        return mutePressed.getAndSet(false);
    }

    @Override
    public boolean consumeCloseNotePress() {
        return closeNotePressed.getAndSet(false);
    }

    @Override
    public boolean consumePickupPress() {
        return pickupPressed.getAndSet(false);
    }

    @Override
    public boolean consumeStrugglePress() {
        return struggleSpacePressed.getAndSet(false);
    }

    @Override
    public boolean consumeWeaponSwitchPress() {
        return weaponSwitchPressed.getAndSet(false);
    }

    @Override
    public boolean consumeReloadPress() {
        return reloadPressed.getAndSet(false);
    }

    @Override
    public boolean consumeDashPress() {
        return dashPressed.getAndSet(false);
    }

    @Override
    public void reset() {
        wDown = false;
        upArrowDown = false;
        sDown = false;
        downArrowDown = false;
        aDown = false;
        leftArrowDown = false;
        dDown = false;
        rightArrowDown = false;
        upPressed = false;
        downPressed = false;
        leftPressed = false;
        rightPressed = false;
        spacePressed = false;
        spaceDown = false;
        dashDown = false;
        weaponSwitchDown = false;
        reloadDown = false;
        pickupDown = false;
        muteDown = false;
        dashPressed.set(false);
        weaponSwitchPressed.set(false);
        reloadPressed.set(false);
        pickupPressed.set(false);
        closeNotePressed.set(false);
        mutePressed.set(false);
        struggleSpacePressed.set(false);
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_ESCAPE) closeNotePressed.set(true);
        if (code == KeyEvent.VK_W) { wDown = true; upPressed = true; }
        if (code == KeyEvent.VK_UP) { upArrowDown = true; upPressed = true; }
        if (code == KeyEvent.VK_S) { sDown = true; downPressed = true; }
        if (code == KeyEvent.VK_DOWN) { downArrowDown = true; downPressed = true; }
        if (code == KeyEvent.VK_A) { aDown = true; leftPressed = true; }
        if (code == KeyEvent.VK_LEFT) { leftArrowDown = true; leftPressed = true; }
        if (code == KeyEvent.VK_D) { dDown = true; rightPressed = true; }
        if (code == KeyEvent.VK_RIGHT) { rightArrowDown = true; rightPressed = true; }
        if (code == KeyEvent.VK_SPACE) {
            spacePressed = true;
            if (!spaceDown) {
                spaceDown = true;
                struggleSpacePressed.set(true);
            }
        }
        if (code == KeyEvent.VK_Q && !dashDown) {
            dashDown = true;
            dashPressed.set(true);
        }
        if (code == KeyEvent.VK_T && !weaponSwitchDown) {
            weaponSwitchDown = true;
            weaponSwitchPressed.set(true);
        }
        if (code == KeyEvent.VK_R && !reloadDown) {
            reloadDown = true;
            reloadPressed.set(true);
        }
        if (code == KeyEvent.VK_E && !pickupDown) {
            pickupDown = true;
            pickupPressed.set(true);
        }
        if (code == KeyEvent.VK_M && !muteDown) {
            muteDown = true;
            mutePressed.set(true);
        }
    }

    @Override
    public void keyReleased(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_W) { wDown = false; upPressed = upArrowDown; }
        if (code == KeyEvent.VK_UP) { upArrowDown = false; upPressed = wDown; }
        if (code == KeyEvent.VK_S) { sDown = false; downPressed = downArrowDown; }
        if (code == KeyEvent.VK_DOWN) { downArrowDown = false; downPressed = sDown; }
        if (code == KeyEvent.VK_A) { aDown = false; leftPressed = leftArrowDown; }
        if (code == KeyEvent.VK_LEFT) { leftArrowDown = false; leftPressed = aDown; }
        if (code == KeyEvent.VK_D) { dDown = false; rightPressed = rightArrowDown; }
        if (code == KeyEvent.VK_RIGHT) { rightArrowDown = false; rightPressed = dDown; }
        if (code == KeyEvent.VK_SPACE) {
            spacePressed = false;
            spaceDown = false;
        }
        if (code == KeyEvent.VK_Q) dashDown = false;
        if (code == KeyEvent.VK_T) weaponSwitchDown = false;
        if (code == KeyEvent.VK_R) reloadDown = false;
        if (code == KeyEvent.VK_E) pickupDown = false;
        if (code == KeyEvent.VK_M) muteDown = false;
    }

    @Override
    public void keyTyped(KeyEvent e) {} // Not needed
}

