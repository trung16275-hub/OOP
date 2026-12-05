package model.floor.pipedream;

import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import map.Room;
import map.WorldMap;
import model.floor.FloorMechanic;
import model.player.Player;

/**
 * Manages Floor 2 ("Pipe Dreams") environmental hazards: passive infection progression,
 * max-infection slow/damage, and room steam-vent cycles with screen-blur recovery.
 */
public final class PipeDreamMechanic implements FloorMechanic {
    private static final double INFECTION_INTERVAL_SECONDS = 2.0;
    private static final int MAX_INFECTION_DAMAGE = 5;
    private static final double MAX_INFECTION_SLOW_MULTIPLIER = 0.65;
    private static final long SLOW_REFRESH_NANOS = 500_000_000L;
    private static final int MAX_CATCHUP_TICKS = 100;
    private static final double STEAM_SCREEN_RECOVERY_SECONDS = 3.0;
    private static final Object INFECTION_SLOW_SOURCE = new Object();

    private double infectionElapsed;
    private double steamBlurRemaining;

    @Override
    public void update(WorldMap world, Player player, double seconds) {
        if (GameClock.isClockPaused()) {
            return;
        }
        if (world == null || player == null || player.isDead()) {
            if (player != null) {
                player.getMovementEffects().removeSlow(INFECTION_SLOW_SOURCE);
            }
            return;
        }
        Room currentRoom = world.getCurrentRoom();
        boolean pauseInfection = world.isFloorCleared()
                || (currentRoom != null && currentRoom.getRoomType() == Room.RoomType.SPAWN);
        if (pauseInfection) {
            player.getMovementEffects().removeSlow(INFECTION_SLOW_SOURCE);
        } else {
            updateInfection(player, seconds);
        }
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

    @Override
    public float getScreenBlurStrength() {
        return getSteamBlurStrength();
    }

    @Override
    public boolean showsInfectionHud() {
        return true;
    }

    private void updateInfection(Player player, double seconds) {
        applyMaxInfectionSlow(player);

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
        applyMaxInfectionSlow(player);
    }

    private static void applyMaxInfectionSlow(Player player) {
        if (player.getInfection() >= 100 && !player.isDead()) {
            player.getMovementEffects().applySlow(
                    INFECTION_SLOW_SOURCE, MAX_INFECTION_SLOW_MULTIPLIER, SLOW_REFRESH_NANOS);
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
