package model.floor.pipedream;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import map.WorldMap;
import model.floor.FloorMechanic;
import model.combatant.player.Player;

/**
 * Manages Floor 2 ("Pipe Dreams") environmental hazards: passive infection progression,
 * stepped infection slowdown, max-infection damage, and room steam-vent cycles with screen-blur recovery.
 */
public final class PipeDreamMechanic implements FloorMechanic {
    private static final double INFECTION_INTERVAL_SECONDS = 2.0;
    private static final int MAX_INFECTION_DAMAGE = 5;
    private static final int INFECTION_SLOW_STEP = 10;
    private static final double SLOW_PER_INFECTION_STEP = 0.035;
    private static final long SLOW_REFRESH_NANOS = 500_000_000L;
    private static final int MAX_CATCHUP_TICKS = 100;
    private static final double STEAM_SCREEN_RECOVERY_SECONDS = 3.0;
    private static final Object INFECTION_SLOW_SOURCE = new Object();

    private double infectionElapsed;
    private double steamBlurRemaining;

    @Override
    public void update(WorldMap world, Player player, double seconds) {
        if (player == null || player.isDead()) {
            if (player != null) {
                player.getMovementEffects().removeSlow(INFECTION_SLOW_SOURCE);
            }
            return;
        }
        updateInfection(player, seconds);
        updateSteamHazards(world, player, seconds);
    }

    @Override
    public void onFloorExit(Player player) {
        if (player != null) {
            player.getMovementEffects().removeSlow(INFECTION_SLOW_SOURCE);
            player.changeInfection(-player.getInfection());
        }
    }

    public float getSteamBlurStrength() {
        return (float) Math.max(0.0, Math.min(1.0, steamBlurRemaining / STEAM_SCREEN_RECOVERY_SECONDS));
    }

    private void updateInfection(Player player, double seconds) {
        // Advances by time spent on the floor, even when standing still or reading notes.
        infectionElapsed += seconds;
        int ticks = 0;
        while (infectionElapsed >= INFECTION_INTERVAL_SECONDS && ticks < MAX_CATCHUP_TICKS) {
            infectionElapsed -= INFECTION_INTERVAL_SECONDS;
            ticks++;
            if (player.getInfection() < 100) {
                player.changeInfection(1);
            } else {
                player.takeDirectDamage(MAX_INFECTION_DAMAGE);
                if (player.isDead()) {
                    break;
                }
            }
        }
        if (ticks == MAX_CATCHUP_TICKS) {
            infectionElapsed = 0;
        }
        applyInfectionSlow(player);
    }

    private static void applyInfectionSlow(Player player) {
        int steps = player.getInfection() / INFECTION_SLOW_STEP;
        if (steps > 0 && !player.isDead()) {
            player.getMovementEffects().applySlow(
                    INFECTION_SLOW_SOURCE, 1.0 - steps * SLOW_PER_INFECTION_STEP, SLOW_REFRESH_NANOS);
        } else {
            player.getMovementEffects().removeSlow(INFECTION_SLOW_SOURCE);
        }
    }

    private void updateSteamHazards(WorldMap world, Player player, double seconds) {
        steamBlurRemaining = Math.max(0.0, steamBlurRemaining - seconds);
        Room currentRoom = world.getCurrentRoom();
        // Keep vents cycling across all rooms, but only the active room can hurt or blur the player.
        for (Room floorRoom : world.getRooms()) {
            Player occupant = floorRoom == currentRoom ? player : null;
            for (SteamHazard hazard : floorRoom.getSteamHazards()) {
                SteamState previous = hazard.getState();
                if (hazard.update(seconds, occupant)) {
                    steamBlurRemaining = STEAM_SCREEN_RECOVERY_SECONDS;
                }
                if (occupant != null && previous == SteamState.NORMAL && hazard.getState() == SteamState.WARNING) {
                    SoundService.play(SoundId.ENEMY_ACID_SIZZLE);
                }
            }
        }
    }
}
