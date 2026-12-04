package game;

import map.Direction;
import model.player.Player;

import java.awt.Rectangle;
import java.awt.geom.RoundRectangle2D;
import java.util.Random;

public final class SteamHazard {
    private static final int PLUME_WIDTH = 20 ;
    private static final int WARNING_SECONDS = 2;
    private static final int ACTIVE_SECONDS = 4;
    private static final int DAMAGE_PER_SECOND = 5;
    private static final double TIME_EPSILON = 1e-9;

    private final int nozzleX;
    private final int nozzleY;
    private final Direction direction;
    private final Random random;
    private final RoundRectangle2D warningPlume;
    private final RoundRectangle2D activePlume;
    private SteamState state = SteamState.NORMAL;
    private double duration;
    private double elapsed;
    private double pendingDamage;

    public SteamHazard(int nozzleX, int nozzleY, Direction direction, int length, long seed) {
        this.nozzleX = nozzleX;
        this.nozzleY = nozzleY;
        this.direction = direction;
        random = new Random(seed);
        warningPlume = plume(24, 16);
        activePlume = plume(length, PLUME_WIDTH);
        startRest();
    }

    public SteamState getState() { return state; }
    public Direction getDirection() { return direction; }
    public int getNozzleX() { return nozzleX; }
    public int getNozzleY() { return nozzleY; }
    public double getElapsed() { return elapsed; }

    public RoundRectangle2D getPlume() {
        return switch (state) {
            case NORMAL -> plume(0, PLUME_WIDTH);
            case WARNING -> warningPlume;
            case ACTIVE -> activePlume;
        };
    }

    public Rectangle getMaxPlumeBounds() {
        return activePlume.getBounds();
    }

    public boolean isActiveAt(Rectangle bounds) {
        return state == SteamState.ACTIVE && activePlume.intersects(bounds);
    }

    private RoundRectangle2D plume(int length, int width) {
        boolean horizontal = direction.getDx() != 0;
        int x = horizontal ? nozzleX + Math.min(0, direction.getDx() * length) : nozzleX - width / 2;
        int y = horizontal ? nozzleY - width / 2 : nozzleY + Math.min(0, direction.getDy() * length);
        return new RoundRectangle2D.Double(x, y, horizontal ? length : width,
                horizontal ? width : length, 16, 16);
    }

    /** Returns whether the player was exposed to active steam during this update. */
    public boolean update(double seconds, Player player) {
        boolean exposed = false;
        while (seconds > 0) {
            double step = Math.min(seconds, duration - elapsed);
            if (step > 0 && player != null && !player.isDead()
                    && isActiveAt(player.getMovementBounds())) {
                exposed = true;
                pendingDamage += step * DAMAGE_PER_SECOND;
                int damage = (int) (pendingDamage + TIME_EPSILON);
                if (damage > 0) {
                    player.takeDirectDamage(damage);
                    pendingDamage -= damage;
                }
            }
            elapsed += step;
            seconds -= step;
            if (elapsed + TIME_EPSILON < duration) return exposed;

            elapsed = 0;
            switch (state) {
                case NORMAL -> {
                    state = SteamState.WARNING;
                    duration = WARNING_SECONDS;
                }
                case WARNING -> {
                    state = SteamState.ACTIVE;
                    duration = ACTIVE_SECONDS;
                }
                case ACTIVE -> startRest();
            }
        }
        return exposed;
    }

    private void startRest() {
        state = SteamState.NORMAL;
        duration = 6 + random.nextDouble() * 6;
    }
}
