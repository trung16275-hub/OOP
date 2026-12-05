package model.combatant;

/**
 * Immutable data-only telegraph descriptors emitted by enemies and rendered by
 * screen-space telegraph overlays without downcasting concrete enemy classes.
 */
public sealed interface CombatTelegraph permits
        CombatTelegraph.Line,
        CombatTelegraph.Circle,
        CombatTelegraph.Tether {

    /** Rectangular directional charge indicator (e.g., Boss1 dash windup). */
    record Line(double startX, double startY, double dirX, double dirY,
                double length, int halfWidth, double progress) implements CombatTelegraph {}

    /** Expanding circular AoE indicator (e.g., Boss1 lunge or Boss2 acid burst). */
    record Circle(double centerX, double centerY, double radius, double progress,
                  boolean acidStyle) implements CombatTelegraph {}

    /** Point-to-point tether indicator (e.g., Boss4 Wall Snatch windup). */
    record Tether(double startX, double startY, double targetX, double targetY,
                  double progress) implements CombatTelegraph {}

}
