package screens.input;

import game.GameInput;

import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe keyboard listener mapping both WASD and Arrow keys identically to
 * 8-direction movement/aiming, plus edge-triggered combat and UI actions.
 */
public class KeyHandler implements KeyListener, GameInput {
    public volatile boolean upPressed, downPressed, rightPressed, leftPressed;
    public volatile boolean spacePressed;

    private volatile boolean wDown, sDown, aDown, dDown;
    private volatile boolean upArrowDown, downArrowDown, leftArrowDown, rightArrowDown;

    private boolean dashDown;
    private boolean weaponSwitchDown;
    private boolean reloadDown;
    private boolean pickupDown;
    private boolean escapeDown;
    private boolean muteDown;
    private boolean spaceDown;
    private final boolean[] slotDown = new boolean[5];

    private final AtomicBoolean dashPressed = new AtomicBoolean();
    private final AtomicBoolean weaponSwitchPressed = new AtomicBoolean();
    private final AtomicInteger pendingWeaponSlot = new AtomicInteger(-1);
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
    public int consumeWeaponSlotPress() {
        return pendingWeaponSlot.getAndSet(-1);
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
        sDown = false;
        aDown = false;
        dDown = false;
        upArrowDown = false;
        downArrowDown = false;
        leftArrowDown = false;
        rightArrowDown = false;
        syncDirections();
        spacePressed = false;
        spaceDown = false;
        dashDown = false;
        weaponSwitchDown = false;
        reloadDown = false;
        pickupDown = false;
        escapeDown = false;
        muteDown = false;
        Arrays.fill(slotDown, false);
        dashPressed.set(false);
        weaponSwitchPressed.set(false);
        pendingWeaponSlot.set(-1);
        reloadPressed.set(false);
        pickupPressed.set(false);
        closeNotePressed.set(false);
        mutePressed.set(false);
        struggleSpacePressed.set(false);
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_ESCAPE && !escapeDown) {
            escapeDown = true;
            closeNotePressed.set(true);
        }
        if (code == KeyEvent.VK_W) wDown = true;
        if (code == KeyEvent.VK_S) sDown = true;
        if (code == KeyEvent.VK_A) aDown = true;
        if (code == KeyEvent.VK_D) dDown = true;
        if (code == KeyEvent.VK_UP) upArrowDown = true;
        if (code == KeyEvent.VK_DOWN) downArrowDown = true;
        if (code == KeyEvent.VK_LEFT) leftArrowDown = true;
        if (code == KeyEvent.VK_RIGHT) rightArrowDown = true;
        syncDirections();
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
        int slotIdx = code - KeyEvent.VK_1;
        if (slotIdx >= 0 && slotIdx < slotDown.length && !slotDown[slotIdx]) {
            slotDown[slotIdx] = true;
            pendingWeaponSlot.set(slotIdx + 1);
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
        if (code == KeyEvent.VK_W) wDown = false;
        if (code == KeyEvent.VK_S) sDown = false;
        if (code == KeyEvent.VK_A) aDown = false;
        if (code == KeyEvent.VK_D) dDown = false;
        if (code == KeyEvent.VK_UP) upArrowDown = false;
        if (code == KeyEvent.VK_DOWN) downArrowDown = false;
        if (code == KeyEvent.VK_LEFT) leftArrowDown = false;
        if (code == KeyEvent.VK_RIGHT) rightArrowDown = false;
        syncDirections();
        if (code == KeyEvent.VK_SPACE) {
            spacePressed = false;
            spaceDown = false;
        }
        if (code == KeyEvent.VK_Q) dashDown = false;
        if (code == KeyEvent.VK_T) weaponSwitchDown = false;
        int slotIdx = code - KeyEvent.VK_1;
        if (slotIdx >= 0 && slotIdx < slotDown.length) {
            slotDown[slotIdx] = false;
        }
        if (code == KeyEvent.VK_R) reloadDown = false;
        if (code == KeyEvent.VK_E) pickupDown = false;
        if (code == KeyEvent.VK_ESCAPE) escapeDown = false;
        if (code == KeyEvent.VK_M) muteDown = false;
    }

    private void syncDirections() {
        upPressed = wDown || upArrowDown;
        downPressed = sDown || downArrowDown;
        leftPressed = aDown || leftArrowDown;
        rightPressed = dDown || rightArrowDown;
    }

    @Override
    public void keyTyped(KeyEvent e) {}
}
