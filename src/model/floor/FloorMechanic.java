package model.floor;

import map.Direction;
import map.Room;
import map.WorldMap;
import model.pickup.Pickup;
import model.combatant.player.Player;

import java.awt.Rectangle;

/**
 * Floor-scoped mechanic controller attached to a {@link WorldMap}.
 * Unifies per-floor environmental hazards, room gating, and progression overrides.
 */
public interface FloorMechanic {

    /** Stateless no-op mechanic for floors or test maps without special floor rules. */
    FloorMechanic NONE = new FloorMechanic() {};

    /** Advances floor-level timers, hazards, and environmental cycles. */
    default void update(WorldMap world, Player player, double seconds) {}

    /** Called after placing the player in a newly entered room. */
    default void onRoomEntered(Room room, Player player) {}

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
