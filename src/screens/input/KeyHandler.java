package screens.input;

import java.awt.event.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class KeyHandler implements KeyListener {
    public boolean upPressed, downPressed, rightPressed, leftPressed;
    public boolean spacePressed;
    private boolean spaceDown;
    private boolean dashDown;
    private final AtomicInteger dashPresses = new AtomicInteger();
    private final AtomicInteger strugglePresses = new AtomicInteger();
    private final AtomicInteger weaponSlotPressed = new AtomicInteger();
    private final boolean[] weaponSlotDown = new boolean[3];
    private final AtomicBoolean almondWaterPressed = new AtomicBoolean();
    private boolean almondWaterDown;
    private boolean reloadDown;
    private boolean reloadPressed;
    private boolean pickupDown;
    private boolean muteDown;
    private final AtomicBoolean pickupPressed = new AtomicBoolean();
    private final AtomicBoolean closeNotePressed = new AtomicBoolean();
    private final AtomicBoolean mutePressed = new AtomicBoolean();

    public boolean consumeMutePress() {
        return mutePressed.getAndSet(false);
    }

    public boolean consumeCloseNotePress() {
        return closeNotePressed.getAndSet(false);
    }

    public boolean consumePickupPress() {
        return pickupPressed.getAndSet(false);
    }

    public int consumeWeaponSlotPress() {
        return weaponSlotPressed.getAndSet(0);
    }

    public boolean consumeAlmondWaterPress() {
        return almondWaterPressed.getAndSet(false);
    }

    public boolean consumeReloadPress() {
        boolean pressed = reloadPressed;
        reloadPressed = false;
        return pressed;
    }

    public int consumeDashPresses() {
        return dashPresses.getAndSet(0);
    }

    public int consumeStrugglePresses() {
        return strugglePresses.getAndSet(0);
    }

    @Override
    public void keyPressed(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_ESCAPE) closeNotePressed.set(true);
        if (code == KeyEvent.VK_W || code == KeyEvent.VK_UP)    upPressed = true;
        if (code == KeyEvent.VK_S || code == KeyEvent.VK_DOWN)  downPressed = true;
        if (code == KeyEvent.VK_A || code == KeyEvent.VK_LEFT)  leftPressed = true;
        if (code == KeyEvent.VK_D || code == KeyEvent.VK_RIGHT) rightPressed = true;
        if (code == KeyEvent.VK_SPACE) {
            spacePressed = true;
            if (!spaceDown) {
                spaceDown = true;
                strugglePresses.incrementAndGet();
            }
        }
        if (code == KeyEvent.VK_Q && !dashDown) {
            dashDown = true;
            dashPresses.incrementAndGet();
        }
        int slot = code - KeyEvent.VK_1;
        if (slot >= 0 && slot < weaponSlotDown.length && !weaponSlotDown[slot]) {
            weaponSlotDown[slot] = true;
            weaponSlotPressed.set(slot + 1);
        }
        if (code == KeyEvent.VK_F && !almondWaterDown) {
            almondWaterDown = true;
            almondWaterPressed.set(true);
        }
        if (code == KeyEvent.VK_R && !reloadDown) {
            reloadDown = true;
            reloadPressed = true;
        }
        if (code == KeyEvent.VK_E && !pickupDown) {
            pickupDown = true;
            pickupPressed.set(true);
            strugglePresses.incrementAndGet();
        }
        if (code == KeyEvent.VK_M && !muteDown) {
            muteDown = true;
            mutePressed.set(true);
        }
    }
    @Override
    public void keyReleased(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_W || code == KeyEvent.VK_UP)    upPressed = false;
        if (code == KeyEvent.VK_S || code == KeyEvent.VK_DOWN)  downPressed = false;
        if (code == KeyEvent.VK_A || code == KeyEvent.VK_LEFT)  leftPressed = false;
        if (code == KeyEvent.VK_D || code == KeyEvent.VK_RIGHT) rightPressed = false;
        if (code == KeyEvent.VK_SPACE) {
            spacePressed = false;
            spaceDown = false;
        }
        if (code == KeyEvent.VK_Q) dashDown = false;
        int slot = code - KeyEvent.VK_1;
        if (slot >= 0 && slot < weaponSlotDown.length) weaponSlotDown[slot] = false;
        if (code == KeyEvent.VK_F) almondWaterDown = false;
        if (code == KeyEvent.VK_R) reloadDown = false;
        if (code == KeyEvent.VK_E) pickupDown = false;
        if (code == KeyEvent.VK_M) muteDown = false;
    }
    @Override
    public void keyTyped(KeyEvent e) {} // Not needed
}

