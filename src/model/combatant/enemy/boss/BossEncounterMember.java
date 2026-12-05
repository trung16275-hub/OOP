package model.combatant.enemy.boss;

/**
 * Participant in a boss encounter whose remaining health contributes to the
 * boss HUD health bar (covering both primary bosses and split minions).
 */
public interface BossEncounterMember {

    /** Display title rendered above the boss health bar. */
    String getHealthBarTitle();

    /** Current remaining hit points of this encounter member. */
    int getHp();

    /** Maximum hit points of this encounter member. */
    int getMaxHp();

    /** Whether this encounter member has been defeated. */
    boolean isDead();

    /** Whether the health bar should use the enraged visual accent. */
    default boolean isHealthBarEnraged() {
        return false;
    }

    /** Optional HP-ratio threshold marker in {@code (0, 1)}, or negative when unused. */
    default double getHealthBarMarkerRatio() {
        return -1.0;
    }
}
