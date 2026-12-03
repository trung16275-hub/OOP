package model.puzzle;

import model.player.Player;
import map.Room;

import java.awt.Rectangle;
import java.util.List;
import java.util.Random;

public final class PasswordPuzzle {
    public static final List<String> PHONE_LETTERS =
            List.of("", "", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ");

    public record Terminal(int x, int y) {}
    public record Clue(int x, int y, String text) {}
    public enum Result { INCOMPLETE, DENIED, GRANTED }

    private final Runnable grantKey;
    private final List<Clue> clues;
    private final Room room;
    private final Terminal terminal;
    private final Random random;
    private final SafeZoneGenerator zoneGenerator = new SafeZoneGenerator();
    private SafeZone safeZone;
    private final BlackoutController blackout;
    private final RoomCorruptionController corruption;
    private final Smiler smiler = new Smiler();
    private boolean completed;
    private double time;

    public PasswordPuzzle(Room room, List<Clue> clues, Terminal terminal, Random random, Runnable grantKey) {
        this.clues = List.copyOf(clues);
        this.room = room;
        this.terminal = terminal;
        this.random = random;
        this.grantKey = grantKey;
        this.blackout = new BlackoutController(random);
        this.corruption = new RoomCorruptionController(random);
    }

    public Result submit(String digits, Player player) {
        if (player.isDead() || completed || corruption.transitioning() || !canUseTerminal(player.getMovementBounds())
                || digits.length() != 4) return Result.INCOMPLETE;
        if (!matches(digits)) {
            corruption.onDenied();
            if (corruption.transitioning()) safeZone = null;
            return Result.DENIED;
        }
        completed = true;
        safeZone = null;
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
        boolean corrupted = corruption.state() == RoomCorruptionController.State.CORRUPTED;
        BlackoutController.State before = blackout.state();
        double exposureTime = blackout.update(delta, corrupted);
        if (blackout.state() == BlackoutController.State.WARNING && before != BlackoutController.State.WARNING) {
            safeZone = zoneGenerator.generate(room, player, blackout.remaining(), random);
            // A blocked or immobilized player must never start a blackout without a reachable light.
            if (safeZone == null) blackout.reset(corrupted);
        }
        boolean inBlackout = blackout.state() == BlackoutController.State.BLACKOUT;
        if (inBlackout || exposureTime > 0) {
            smiler.update(player, exposureTime, true, isSafe(player.getMovementBounds()));
        }
        if (!inBlackout && !player.isDead()) smiler.update(player, 0, false, false);
        if (!inBlackout && !warning()) safeZone = null;
    }

    public void onExit(Player player) {
        safeZone = null;
        blackout.reset(corruption.state() == RoomCorruptionController.State.CORRUPTED);
        smiler.update(player, 0, false, false);
    }

    public boolean isSafe(Rectangle feet) {
        return safeZone != null && safeZone.contains(feet);
    }

    public boolean canUseTerminal(Rectangle feet) {
        return !completed && Math.hypot(feet.getCenterX() - terminal().x(),
                feet.getCenterY() - terminal().y()) <= 38;
    }

    public Terminal terminal() { return terminal; }
    public SafeZone safeZone() { return safeZone; }
    public boolean warning() {
        return !completed && !corruption.transitioning() && blackout.state() == BlackoutController.State.WARNING;
    }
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
