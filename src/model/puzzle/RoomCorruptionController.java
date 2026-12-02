package model.puzzle;

import java.util.Random;

public final class RoomCorruptionController {
    public enum State { NORMAL, CORRUPTED }
    public enum Event { NONE, FACE, LAMP, SHADOW, CLUE, MESSAGE }

    private final Random random;
    private State state = State.NORMAL;
    private Event event = Event.NONE;
    private double transitionLeft;
    private double glitchLeft;
    private double eventLeft;
    private double cooldown;
    private String message = "";

    public RoomCorruptionController(Random random) {
        this.random = random;
    }

    public void onDenied() {
        if (state == State.NORMAL) {
            state = State.CORRUPTED;
            transitionLeft = 2.6;
            cooldown = random.nextDouble(5, 12);
        } else {
            glitchLeft = 0.45;
        }
    }

    public void update(double delta) {
        glitchLeft = Math.max(0, glitchLeft - delta);
        if (transitioning()) {
            transitionLeft = Math.max(0, transitionLeft - delta);
            return;
        }
        if (state != State.CORRUPTED) return;
        if (event != Event.NONE) {
            eventLeft -= delta;
            if (eventLeft <= 0) event = Event.NONE;
        } else {
            cooldown -= delta;
            if (cooldown <= 0) {
                event = Event.values()[random.nextInt(1, Event.values().length)];
                eventLeft = event == Event.MESSAGE ? 2.5 : random.nextDouble(0.25, 0.8);
                cooldown = random.nextDouble(5, 12);
                message = switch (random.nextInt(4)) {
                    case 0 -> "YOU ARE NOT ALONE";
                    case 1 -> "IT CAN SEE YOU";
                    case 2 -> "STAY IN THE LIGHT";
                    default -> "WRONG AGAIN?";
                };
            }
        }
    }

    public State state() { return state; }
    public boolean transitioning() { return transitionLeft > 0; }
    public boolean forceCloseKeypad() { return transitioning() && transitionLeft <= 1.85; }
    public boolean blackoutScreen() { return transitionLeft > 0.55 && transitionLeft <= 1.55; }
    public boolean showDecay() { return state == State.CORRUPTED && transitionLeft <= 0.55; }
    public boolean glitching() { return transitioning() || glitchLeft > 0; }
    public Event event() { return event; }
    public String message() { return event == Event.MESSAGE ? message : ""; }
}
