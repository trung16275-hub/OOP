package game;

/**
 * Immutable end-of-run statistics displayed on the Game Over and Victory screens.
 */
public record RunSummary(int floorReached, int kills, double elapsedSeconds, boolean won) {

    public RunSummary {
        floorReached = Math.max(1, floorReached);
        kills = Math.max(0, kills);
        elapsedSeconds = Double.isFinite(elapsedSeconds) ? Math.max(0.0, elapsedSeconds) : 0.0;
    }

    public String formattedDuration() {
        int totalSeconds = (int) Math.floor(elapsedSeconds);
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }
}
