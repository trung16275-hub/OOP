package model.puppet;

import map.Direction;
import map.Room;
import map.TileType;
import model.player.Player;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A self-contained hallucination. Its room and apparition never enter the world map or combat system. */
public final class MindSmiler {
    public enum Phase { ARRIVAL, CHASE, CAUGHT, WATCHING, BLACKOUT, WAKE, AMBUSH, REVEAL, DONE }

    private static final int TILE = Room.TILE_SIZE;
    private static final int DOOR_X = 27 * TILE + 16;
    private static final int DOOR_Y = 6 * TILE + 16;
    private final Room room = new Room(Room.RoomSize.SCREEN, Room.RoomType.NORMAL);
    private final Random random;
    private final double returnX;
    private final double returnY;
    private final boolean returnFacingLeft;
    private Phase phase = Phase.ARRIVAL;
    private double elapsed;
    private double x = 25 * TILE + 16;
    private double y = 12 * TILE + 16;
    private double headingX = 1;
    private double headingY;

    MindSmiler(Player player, Random random) {
        this.random = random;
        returnX = player.getX();
        returnY = player.getY();
        returnFacingLeft = player.isFacingLeft();
        headingX = returnFacingLeft ? -1 : 1;
        for (int[] pillar : new int[][]{{9, 7}, {16, 11}, {22, 7}}) {
            for (int dx = 0; dx < 2; dx++) {
                for (int dy = 0; dy < 2; dy++) room.setTile(pillar[0] + dx, pillar[1] + dy, TileType.WALL);
            }
        }
        placeFeet(player, 5 * TILE + 16, 12 * TILE + 16);
        player.cancelDash();
    }

    public void update(Player player, double delta, double dx, double dy, boolean dash, boolean interact,
                       boolean legs) {
        elapsed += delta;
        player.setMoving(false);
        switch (phase) {
            case ARRIVAL -> advanceAfter(0.8, Phase.CHASE);
            case CHASE -> {
                movePlayer(player, dx, dy, dash, legs);
                pursue(player, legs);
                Rectangle feet = player.getMovementBounds();
                if (Point.distance(x, y, feet.getCenterX(), feet.getCenterY()) <= 22) enter(Phase.CAUGHT, player);
                else advanceAfter(10, Phase.WATCHING);
            }
            case CAUGHT -> advanceAfter(0.25, Phase.BLACKOUT);
            case WATCHING -> advanceAfter(1, Phase.BLACKOUT);
            case BLACKOUT -> {
                if (elapsed >= 0.55) {
                    relocate(player);
                    enter(Phase.WAKE, player);
                }
            }
            case WAKE -> {
                movePlayer(player, dx, dy, dash, legs);
                if (interact && nearDoor(player)) {
                    Rectangle feet = player.getMovementBounds();
                    x = feet.getCenterX() - headingX * 38;
                    y = feet.getCenterY() - headingY * 38;
                    enter(Phase.AMBUSH, player);
                }
            }
            case AMBUSH -> advanceAfter(0.75, Phase.REVEAL);
            case REVEAL -> {
                if (elapsed >= 2.2) {
                    player.setX(returnX);
                    player.setY(returnY);
                    player.setFacingLeft(returnFacingLeft);
                    player.cancelDash();
                    enter(Phase.DONE, player);
                }
            }
            case DONE -> { }
        }
    }

    private void movePlayer(Player player, double dx, double dy, boolean dash, boolean legs) {
        double length = Math.hypot(dx, dy);
        if (length > 0) {
            dx /= length;
            dy /= length;
        }
        if (dash && !legs) player.startDash(dx, dy);
        double px = player.getX();
        double py = player.getY();
        player.updateMovement(dx, dy, room, legs ? 0.5 : 1);
        double movedX = player.getX() - px;
        double movedY = player.getY() - py;
        double moved = Math.hypot(movedX, movedY);
        if (moved > 0) {
            headingX = movedX / moved;
            headingY = movedY / moved;
            if (movedX != 0) player.setFacingLeft(movedX < 0);
            player.setFlashlightDirection(headingX, headingY);
            player.setMoving(true);
        }
    }

    private void pursue(Player player, boolean legs) {
        Rectangle feet = player.getMovementBounds();
        double tx = feet.getCenterX();
        double ty = feet.getCenterY();
        if (!clearPath(tx, ty)) {
            Point waypoint = nextWaypoint((int) tx / TILE, (int) ty / TILE);
            if (waypoint == null) return;
            tx = waypoint.x;
            ty = waypoint.y;
        }
        double distance = Point.distance(x, y, tx, ty);
        if (distance == 0) return;
        double speed = 1.1 * player.getSpeed() * player.getMovementEffects().getSpeedMultiplier();
        double step = Math.min(distance, speed * (legs ? 0.5 : 1));
        x += (tx - x) * step / distance;
        y += (ty - y) * step / distance;
    }

    private boolean clearPath(double tx, double ty) {
        int steps = Math.max(1, (int) Math.ceil(Point.distance(x, y, tx, ty) / 8));
        for (int i = 1; i <= steps; i++) {
            double fraction = (double) i / steps;
            int px = (int) (x + (tx - x) * fraction);
            int py = (int) (y + (ty - y) * fraction);
            if (room.checkCollision(new Rectangle(px - 6, py - 6, 12, 12))) return false;
        }
        return true;
    }

    private Point nextWaypoint(int targetX, int targetY) {
        Point start = new Point((int) x / TILE, (int) y / TILE);
        Point target = new Point(targetX, targetY);
        if (start.equals(target)) return null;
        Point[][] previous = new Point[room.getWidth()][room.getHeight()];
        ArrayDeque<Point> queue = new ArrayDeque<>();
        queue.add(start);
        previous[start.x][start.y] = start;
        while (!queue.isEmpty()) {
            Point tile = queue.removeFirst();
            if (tile.equals(target)) {
                while (!previous[tile.x][tile.y].equals(start)) tile = previous[tile.x][tile.y];
                int px = tile.x * TILE + 16;
                int py = tile.y * TILE + 16;
                return clearPath(px, py) ? new Point(px, py)
                        : new Point(start.x * TILE + 16, start.y * TILE + 16);
            }
            for (Direction dir : Direction.values()) {
                int nx = tile.x + dir.getDx();
                int ny = tile.y + dir.getDy();
                if (room.getTile(nx, ny) != TileType.FLOOR || previous[nx][ny] != null) continue;
                previous[nx][ny] = tile;
                queue.addLast(new Point(nx, ny));
            }
        }
        return null;
    }

    private void relocate(Player player) {
        List<Point> candidates = new ArrayList<>();
        Rectangle feet = player.getMovementBounds();
        for (int tx = 3; tx <= 28; tx++) {
            for (int ty = 5; ty <= 14; ty++) {
                int px = tx * TILE + 16;
                int py = ty * TILE + 16;
                Rectangle bounds = new Rectangle(px - feet.width / 2, py - feet.height / 2, feet.width, feet.height);
                if (!room.checkCollision(bounds) && Point.distance(px, py, DOOR_X, DOOR_Y) >= 110) {
                    candidates.add(new Point(px, py));
                }
            }
        }
        Point target = candidates.get(random.nextInt(candidates.size()));
        placeFeet(player, target.x, target.y);
        player.cancelDash();
    }

    private void placeFeet(Player player, int x, int y) {
        Rectangle feet = player.getMovementBounds();
        player.setX(player.getX() + x - feet.getCenterX());
        player.setY(player.getY() + y - feet.getCenterY());
    }

    private void advanceAfter(double duration, Phase next) {
        if (elapsed >= duration) {
            phase = next;
            elapsed = 0;
        }
    }

    private void enter(Phase next, Player player) {
        phase = next;
        elapsed = 0;
        player.cancelDash();
    }

    public boolean doorVisible() { return phase == Phase.WAKE && elapsed >= 5; }

    public boolean nearDoor(Player player) {
        Rectangle feet = player.getMovementBounds();
        return doorVisible() && Point.distance(DOOR_X, DOOR_Y, feet.getCenterX(), feet.getCenterY()) <= 44;
    }

    public Room room() { return room; }
    public Phase phase() { return phase; }
    public double elapsed() { return elapsed; }
    public double x() { return x; }
    public double y() { return y; }
    public int doorX() { return DOOR_X; }
    public int doorY() { return DOOR_Y; }
}
