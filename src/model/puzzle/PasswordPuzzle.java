package model.puzzle;

import model.player.Player;

import java.awt.Rectangle;
import java.util.List;
import java.util.Random;

public final class PasswordPuzzle {
    public static final List<String> PHONE_LETTERS =
            List.of("", "", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ");

    public record Clue(int x, int y, String text) {}
    public enum Result { INCOMPLETE, DENIED, GRANTED }

    private final Runnable grantKey;
    private final List<Clue> clues;
    private final List<SafeZone> safeZones;
    private final BlackoutController blackout;
    private final RoomCorruptionController corruption;
    private final Smiler smiler = new Smiler();
    private boolean completed;
    private double time;

    public PasswordPuzzle(List<Clue> clues, List<SafeZone> safeZones, Random random, Runnable grantKey) {
        this.clues = List.copyOf(clues);
        this.safeZones = List.copyOf(safeZones);
        this.grantKey = grantKey;
        this.blackout = new BlackoutController(random);
        this.corruption = new RoomCorruptionController(random);
    }

    public Result submit(String digits, Player player) {
        if (player.isDead() || completed || corruption.transitioning() || !canUseTerminal(player.getMovementBounds())
                || digits.length() != 4) return Result.INCOMPLETE;
        if (!matches(digits)) {
            corruption.onDenied();
            return Result.DENIED;
        }
        completed = true;
        grantKey.run();
        blackout.reset(false);
        smiler.update(player, 0, false, false);
        return Result.GRANTED;
    }

    private boolean matches(String digits) {
        String password = "HUST";
        for (int i = 0; i < password.length(); i++) {
            int digit = digits.charAt(i) - '0';
            if (digit < 2 || digit > 9 || PHONE_LETTERS.get(digit).indexOf(password.charAt(i)) < 0) {
                return false;
            }
        }
        return true;
    }

    public void update(Player player, double delta) {
        time += delta;
        boolean wasTransitioning = corruption.transitioning();
        corruption.update(delta);
        if (completed) return;
        if (wasTransitioning) {
            if (!corruption.transitioning()) blackout.reset(true);
            smiler.update(player, delta, false, false);
            return;
        }
        double exposureTime = blackout.update(delta, corruption.state() == RoomCorruptionController.State.CORRUPTED);
        boolean inBlackout = blackout.state() == BlackoutController.State.BLACKOUT;
        if (inBlackout || exposureTime > 0) {
            smiler.update(player, exposureTime, true, isSafe(player.getMovementBounds()));
        }
        if (!inBlackout && !player.isDead()) smiler.update(player, 0, false, false);
    }

    public void onExit(Player player) {
        blackout.reset(corruption.state() == RoomCorruptionController.State.CORRUPTED);
        smiler.update(player, 0, false, false);
    }

    public boolean isSafe(Rectangle feet) {
        return safeZones.stream().anyMatch(zone -> zone.contains(feet));
    }

    public boolean canUseTerminal(Rectangle feet) {
        return !completed && Math.hypot(feet.getCenterX() - terminal().x(),
                feet.getCenterY() - terminal().y()) <= 38;
    }

    public SafeZone terminal() { return safeZones.get(safeZones.size() - 1); }
    public List<SafeZone> safeZones() { return safeZones; }
    public List<Clue> clues() { return clues; }
    public BlackoutController blackout() { return blackout; }
    public RoomCorruptionController corruption() { return corruption; }
    public Smiler smiler() { return smiler; }
    public boolean completed() { return completed; }
    public double time() { return time; }

    public float darkness() {
        return completed || corruption.transitioning() ? 0 : blackout.darkness();
    }

    public float lampIntensity(int index) {
        if (completed) return 0.83f;
        double wave = Math.sin(time * 43 + index * 1.9) * Math.cos(time * 29);
        if (corruption.glitching()) return wave > 0 ? 0.95f : 0.09f;
        if (darkness() == 1) return 0;
        if (corruption.event() == RoomCorruptionController.Event.LAMP && index == 0) return 0;
        float base = corruption.showDecay() ? 0.65f : 0.9f;
        if (wave > 0.52 && (corruption.showDecay() || darkness() > 0)) base *= 0.44f;
        return base * (1 - darkness());
    }
}
