package game;

/**
 * Input abstraction consumed by headless simulation ({@link GameSession}) and
 * entity controllers so gameplay logic does not depend on AWT listeners.
 */
public interface GameInput {

    /**
     * Returns whether upward movement is currently held.
     *
     * @return {@code true} while up is pressed
     */
    boolean isUpPressed();

    /**
     * Returns whether downward movement is currently held.
     *
     * @return {@code true} while down is pressed
     */
    boolean isDownPressed();

    /**
     * Returns whether leftward movement is currently held.
     *
     * @return {@code true} while left is pressed
     */
    boolean isLeftPressed();

    /**
     * Returns whether rightward movement is currently held.
     *
     * @return {@code true} while right is pressed
     */
    boolean isRightPressed();

    /**
     * Returns whether the primary attack / action key is currently held.
     *
     * @return {@code true} while attack is pressed
     */
    boolean isAttackPressed();

    /**
     * Consumes a pending dash edge trigger.
     *
     * @return {@code true} if dash was pressed since the previous poll
     */
    boolean consumeDashPress();

    /**
     * Consumes a pending weapon-switch edge trigger.
     *
     * @return {@code true} if weapon switch was pressed since the previous poll
     */
    boolean consumeWeaponSwitchPress();

    /**
     * Consumes a pending direct weapon hotbar key ({@code 1..5}), or {@code -1} if none.
     *
     * @return requested 1-based slot number or {@code -1}
     */
    default int consumeWeaponSlotPress() {
        return -1;
    }

    /**
     * Consumes a pending reload edge trigger.
     *
     * @return {@code true} if reload was pressed since the previous poll
     */
    boolean consumeReloadPress();

    /**
     * Consumes a pending pickup / interact edge trigger.
     *
     * @return {@code true} if pickup was pressed since the previous poll
     */
    boolean consumePickupPress();

    /**
     * Consumes a pending close-note / escape edge trigger.
     *
     * @return {@code true} if escape was pressed since the previous poll
     */
    boolean consumeCloseNotePress();

    /**
     * Consumes a pending mute-toggle edge trigger.
     *
     * @return {@code true} if mute was pressed since the previous poll
     */
    boolean consumeMutePress();

    /**
     * Consumes a pending struggle edge trigger.
     *
     * @return {@code true} if struggle was pressed since the previous poll
     */
    boolean consumeStrugglePress();

    /**
     * Clears all held and edge-triggered input state.
     */
    void reset();
}
