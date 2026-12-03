package game;

import map.Direction;
import model.player.Player;

import java.awt.Rectangle;
import java.awt.geom.RoundRectangle2D;

public final class SteamHazard {
    private static final int BASE_REST_SECONDS = 12;
    private static final int WARNING_SECONDS = 2;
    private static final int ACTIVE_SECONDS = 4;
    private static final int DAMAGE_PER_SECOND = 5;
    private static final double TIME_EPSILON = 1e-9;
    private static final int PLUME_WIDTH = 32;
    public static final String PIPE_SPRITE = "/floor2/props/prop_leaking_pipe_0.png";

    private final Direction direction;
    private final Rectangle pipeBounds;
    private final int nozzleX;
    private final int nozzleY;
    private final int roomSpan;
    private SteamState state = SteamState.NORMAL;
    private double elapsed;
    private double exposure;

    public SteamHazard(int x, int y, Direction direction, int roomSpan, double initialElapsed) {
        this.direction = direction;
        nozzleX = x;
        nozzleY = y;
        this.roomSpan = roomSpan;
        pipeBounds = new Rectangle(x - (direction == Direction.EAST ? 28 : 6), y - 17, 34, 34);
        elapsed = initialElapsed;
    }

    public SteamState getState() { return state; }
    public Direction getDirection() { return direction; }
    public double getElapsed() { return elapsed; }
    public Rectangle getPipeBounds() { return new Rectangle(pipeBounds); }
    public RoundRectangle2D getPlume() {
        return switch (state) {
            case NORMAL -> plume(0, PLUME_WIDTH);
            case WARNING -> plume(24, 16);
            case ACTIVE -> plume(roomSpan, PLUME_WIDTH);
        };
    }

    private RoundRectangle2D plume(double length, int width) {
        double x = direction == Direction.WEST ? nozzleX - length : nozzleX;
        return new RoundRectangle2D.Double(x, nozzleY - width / 2.0, length, width, 20, width);
    }

    public Rectangle getMaxPlumeBounds() {
        return plume(roomSpan, PLUME_WIDTH).getBounds();
    }

    public Rectangle getPlacementBounds() {
        return pipeBounds.union(getMaxPlumeBounds());
    }

    public void update(double seconds, int keysCollected, Player player) {
        while (seconds > 0) {
            double duration = switch (state) {
                case NORMAL -> BASE_REST_SECONDS - 2 * Math.min(3, keysCollected);
                case WARNING -> WARNING_SECONDS;
                case ACTIVE -> ACTIVE_SECONDS;
            };
            double step = Math.min(seconds, Math.max(0, duration - elapsed));
            elapsed += step;
            if (state == SteamState.ACTIVE) applySteamDamage(player, step);
            seconds -= step;
            if (elapsed + TIME_EPSILON < duration) return;

            // Chia thời gian tại ranh giới trạng thái để chỉ tính sát thương khi phun mạnh.
            state = switch (state) {
                case NORMAL -> SteamState.WARNING;
                case WARNING -> SteamState.ACTIVE;
                case ACTIVE -> SteamState.NORMAL;
            };
            elapsed = 0;
            exposure = 0;
        }
    }

    private void applySteamDamage(Player player, double seconds) {
        if (player == null || player.isDead() || !getPlume().intersects(player.getMovementBounds())) {
            exposure = 0;
            return;
        }
        exposure += seconds;
        while (exposure + TIME_EPSILON >= 1 && !player.isDead()) {
            player.takeDirectDamage(DAMAGE_PER_SECOND);
            exposure = Math.max(0, exposure - 1);
        }
    }
}
