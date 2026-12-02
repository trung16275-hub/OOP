package model.puzzle;

import java.util.Random;

public final class BlackoutController {
    public enum State { NORMAL, DIMMING, BLACKOUT, RECOVERY }

    private final Random random;
    private State state;
    private double elapsed;
    private double duration;

    public BlackoutController(Random random) {
        this.random = random;
        reset(false);
    }

    public void reset(boolean corrupted) {
        enter(State.NORMAL, corrupted);
    }

    public double update(double delta, boolean corrupted) {
        double blackoutTime = 0;
        double previousElapsed = elapsed;
        elapsed += delta;
        while (elapsed >= duration) {
            if (state == State.BLACKOUT) blackoutTime += duration - previousElapsed;
            double overflow = elapsed - duration;
            enter(switch (state) {
                case NORMAL -> State.DIMMING;
                case DIMMING -> State.BLACKOUT;
                case BLACKOUT -> State.RECOVERY;
                case RECOVERY -> State.NORMAL;
            }, corrupted);
            elapsed = overflow;
            previousElapsed = 0;
        }
        if (state == State.BLACKOUT) blackoutTime += elapsed - previousElapsed;
        return blackoutTime;
    }

    private void enter(State next, boolean corrupted) {
        state = next;
        elapsed = 0;
        duration = switch (next) {
            case NORMAL -> corrupted ? random.nextDouble(10, 15) : random.nextDouble(15, 25);
            case DIMMING -> corrupted ? 4 : 6;
            case BLACKOUT -> corrupted ? random.nextDouble(12, 15) : random.nextDouble(8, 12);
            case RECOVERY -> 2;
        };
    }

    public State state() { return state; }

    public float darkness() {
        float t = (float) (elapsed / duration);
        float smooth = t * t * (3 - 2 * t);
        return switch (state) {
            case NORMAL -> 0;
            case DIMMING -> smooth;
            case BLACKOUT -> 1;
            case RECOVERY -> 1 - smooth;
        };
    }
}
