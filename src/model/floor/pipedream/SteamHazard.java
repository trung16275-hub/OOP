package model.floor.pipedream;

import map.Direction;
import model.player.Player;

import java.awt.Rectangle;
import java.awt.geom.RoundRectangle2D;
import java.util.Random;

/**
 * Wall-mounted Floor 2 steam vent hazard cycling through NORMAL -> WARNING -> ACTIVE.
 */
public final class SteamHazard {
    private static final int PLUME_WIDTH = 20;
    private static final int WARNING_PLUME_LENGTH = 24;
    private static final int WARNING_PLUME_WIDTH = 16;
    private static final int PLUME_ARC_SIZE = 16;
    private static final double REST_MIN_SECONDS = 6.0;
    private static final double REST_VARIANCE_SECONDS = 6.0;
    private static final double WARNING_SECONDS = 2.0;
    private static final double ACTIVE_SECONDS = 4.0;
    private static final int DAMAGE_PER_SECOND = 5;
    private static final double TIME_EPSILON = 1e-9;

    private final int nozzleX;
    private final int nozzleY;
    private final Direction direction;
    private final Random random;
    private final RoundRectangle2D normalPlume;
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
        this.random = new Random(seed);
        this.normalPlume = createPlume(0, PLUME_WIDTH);
        this.warningPlume = createPlume(WARNING_PLUME_LENGTH, WARNING_PLUME_WIDTH);
        this.activePlume = createPlume(length, PLUME_WIDTH);
        startRest();
    }

    public SteamState getState() {
        return state;
    }

    public Direction getDirection() {
        return direction;
    }

    public int getNozzleX() {
        return nozzleX;
    }

    public int getNozzleY() {
        return nozzleY;
    }

    public double getElapsed() {
        return elapsed;
    }

    public RoundRectangle2D getPlume() {
        return switch (state) {
            case NORMAL -> normalPlume;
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

    /** Returns whether the player was exposed to active steam during this update. */
    public boolean update(double seconds, Player player) {
        boolean exposed = false;
        while (seconds > 0) {
            double step = Math.min(seconds, duration - elapsed);
            if (step > 0 && applyExposureDamage(step, player)) {
                exposed = true;
            }
            elapsed += step;
            seconds -= step;
            if (elapsed + TIME_EPSILON < duration) {
                return exposed;
            }
            advanceState();
        }
        return exposed;
    }

    private boolean applyExposureDamage(double stepSeconds, Player player) {
        if (player == null || player.isDead() || !isActiveAt(player.getMovementBounds())) {
            pendingDamage = 0;
            return false;
        }
        pendingDamage += stepSeconds * DAMAGE_PER_SECOND;
        int damage = (int) (pendingDamage + TIME_EPSILON);
        if (damage > 0) {
            player.takeDirectDamage(damage);
            pendingDamage -= damage;
        }
        return true;
    }

    private void advanceState() {
        elapsed = 0;
        pendingDamage = 0;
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

    private void startRest() {
        state = SteamState.NORMAL;
        duration = REST_MIN_SECONDS + random.nextDouble() * REST_VARIANCE_SECONDS;
    }

    private RoundRectangle2D createPlume(int length, int width) {
        boolean horizontal = direction.getDx() != 0;
        int x = horizontal ? nozzleX + Math.min(0, direction.getDx() * length) : nozzleX - width / 2;
        int y = horizontal ? nozzleY - width / 2 : nozzleY + Math.min(0, direction.getDy() * length);
        int plumeW = horizontal ? length : width;
        int plumeH = horizontal ? width : length;
        return new RoundRectangle2D.Double(x, y, plumeW, plumeH, PLUME_ARC_SIZE, PLUME_ARC_SIZE);
    }
}
