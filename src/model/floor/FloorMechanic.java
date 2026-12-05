package model.floor;

import map.Direction;
import map.Room;
import map.WorldMap;
import model.floor.darkness.SafeZone;
import model.pickup.Pickup;
import model.player.Player;
import model.prop.RoomProp;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

/**
 * Floor-scoped mechanic controller attached to a {@link WorldMap}.
 * Unifies per-floor environmental hazards, room gating, progression overrides,
 * and read-only HUD/renderer view models.
 */
public interface FloorMechanic {

    /** Stateless no-op mechanic for floors or test maps without special floor rules. */
    FloorMechanic NONE = new FloorMechanic() {};

    /** Lighting/darkness state snapshot consumed by lighting and overlay renderers. */
    record LightingView(boolean blackout, float roomPower, SafeZone safeZone,
                        List<Point> apparitions, boolean showDoorWarning) {
        public static final LightingView DEFAULT = new LightingView(false, 1f, null, List.of(), false);
    }

    /** Custom floor HUD progress card and top room banner snapshot. */
    record ProgressHudView(String primaryLine, String secondaryLine, String roomBanner) {
    }

    /** World-space Floor 3 exit terminal readout descriptor. */
    record ExitTerminalOverlay(RoomProp terminalProp, int keysInserted, int keysRequired, boolean unlocked) {
    }

    /** Advances floor-level timers, hazards, and environmental cycles. */
    default void update(WorldMap world, Player player, double seconds) {}

    /** Checks immediate floor-lethal state transitions after movement or knockback. */
    default boolean checkImmediateDanger(WorldMap world, Room room, Player player) {
        return false;
    }

    /** Returns whether the player is currently allowed to cross into {@code destination}. */
    default boolean canEnterRoom(Room destination, Direction dir, Player player) {
        return true;
    }

    /** Returns whether this floor mechanic has taken over the screen for a death sequence. */
    default boolean isHandlingDeath() {
        return false;
    }

    /** Advances a death sequence takeover; returns true once the game-over transition should fire. */
    default boolean advanceDeathHandling(double seconds) {
        return false;
    }

    /** Returns normalized death overlay progress in {@code [0, 1]} when active, or negative otherwise. */
    default float getDeathOverlayProgress() {
        return -1f;
    }

    /** Returns screen-blur effect strength in {@code [0, 1]} (0 = none). */
    default float getScreenBlurStrength() {
        return 0f;
    }

    /** Returns true if a floor transition just occurred that should interrupt an open note. */
    default boolean shouldInterruptNote() {
        return false;
    }

    /** Returns whether key-ambush enemies should currently be suppressed by this floor mechanic. */
    default boolean suppressesAmbushEnemies(Room room) {
        return false;
    }

    /** Returns true when this floor manages boss-room key progression itself instead of WorldMap. */
    default boolean handlesKeyProgression() {
        return false;
    }

    /** Returns whether this floor displays the infection status meter on the HUD. */
    default boolean showsInfectionHud() {
        return false;
    }

    /** Returns a custom floor progress HUD snapshot, or {@code null} to render the standard key counter. */
    default ProgressHudView getProgressHudView(Room room) {
        return null;
    }

    /** Returns an exit-terminal world overlay descriptor for {@code room}, or {@code null}. */
    default ExitTerminalOverlay getExitTerminalOverlay(Room room) {
        return null;
    }

    /** Returns the active room lighting/darkness snapshot for {@code room}. */
    default LightingView getLightingView(int floorLevel, Room room) {
        return LightingView.DEFAULT;
    }

    /** Returns whether the spawn room should receive {@code StartingLoadout} pickups on floor entry. */
    default boolean spawnsFloorLoadout() {
        return true;
    }

    /** Attempts a floor-specific interaction on pickup/interact key press. */
    default boolean tryInteract(WorldMap world, Player player) {
        return false;
    }

    /** Returns a high-priority floor-specific interaction prompt, or null to fall back to standard prompts. */
    default String getInteractionPrompt(WorldMap world, Room room, Rectangle playerBounds) {
        return null;
    }

    /** Returns the prompt to display for a nearby pickup, allowing floor-specific overrides. */
    default String getPickupPrompt(Pickup pickup) {
        return pickup == null ? null : pickup.prompt();
    }

    /** Cleans up floor-specific player effects before leaving the floor. */
    default void onFloorExit(Player player) {}
}
