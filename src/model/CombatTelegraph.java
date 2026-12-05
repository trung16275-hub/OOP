package model;

/**
 * Immutable data-only telegraph descriptors emitted by enemies and rendered by
 * screen-space telegraph overlays without downcasting concrete enemy classes.
 */
public sealed interface CombatTelegraph permits
        CombatTelegraph.Line,
        CombatTelegraph.Circle,
        CombatTelegraph.Tether,
        CombatTelegraph.GrabStruggle,
        CombatTelegraph.Cone {

    /** Rectangular directional charge indicator (e.g., Boss1 dash windup). */
    record Line(double startX, double startY, double dirX, double dirY,
                double length, int halfWidth, double progress) implements CombatTelegraph {}

    /** Expanding circular AoE indicator (e.g., Boss1 lunge or Boss2 acid burst). */
    record Circle(double centerX, double centerY, double radius, double progress,
                  boolean acidStyle) implements CombatTelegraph {}

    /** Dashed tether telegraph pointing from an anchor to a locked target (e.g., Boss4 snatch). */
    record Tether(double startX, double startY, double targetX, double targetY,
                  double progress) implements CombatTelegraph {}

    /** Player struggle prompt bar shown above the player while grabbed by an enemy. */
    record GrabStruggle(int progress, int required) implements CombatTelegraph {}

    /** Conical breath indicator (e.g., Scald-Hound steam burst). */
    record Cone(double centerX, double centerY, double dirX, double dirY,
                double range, double halfAngleRad, double progress) implements CombatTelegraph {}
}
