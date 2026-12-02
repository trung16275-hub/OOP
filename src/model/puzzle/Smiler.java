package model.puzzle;

import model.player.Player;

public final class Smiler {
    public enum State { HIDDEN, WATCHING, HUNTING, KILL }

    private static final double KILL_DELAY = 2;
    private State state = State.HIDDEN;
    private double exposure;

    public void update(Player player, double delta, boolean blackout, boolean safe) {
        if (!blackout || safe) {
            exposure = 0;
            state = blackout ? State.WATCHING : State.HIDDEN;
            return;
        }
        exposure += delta;
        if (exposure >= KILL_DELAY - 1e-9) {
            state = State.KILL;
            player.takeDirectDamage(player.getHp());
        } else {
            state = exposure >= 0.5 ? State.HUNTING : State.WATCHING;
        }
    }

    public State state() { return state; }
    public double exposure() { return exposure; }
}
