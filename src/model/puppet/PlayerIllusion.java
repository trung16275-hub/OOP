package model.puppet;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;
import java.util.Random;
import map.Room;
import model.player.Player;

public final class PlayerIllusion {
    public record Pose(double x, double y, boolean left, boolean moving) {
        static Pose from(Player player) {
            return new Pose(player.getX(), player.getY(), player.isFacingLeft(), player.isMoving());
        }
    }

    private final int role;
    private final int width;
    private final int height;
    private Pose pose;
    private Point target;
    private double wait;
    private int terminalIndex;
    private boolean interacting;
    private boolean reachedTerminal;

    PlayerIllusion(int role, Point position, Player player) {
        this.role = role;
        width = player.getWidth();
        height = player.getHeight();
        pose = new Pose(position.x - width / 2.0, position.y - height + 18, false, false);
    }

    void update(Room room, Player player, Pose replay, List<PuppetPuzzle.Station> decoys,
                double delta, Random random) {
        interacting = false;
        if (role == 1 && replay != null && fits(room, replay.x(), replay.y())) {
            pose = replay;
            return;
        }
        if (role == 2) {
            double dx = player.getX() - pose.x();
            double dy = player.getY() - pose.y();
            if (Math.hypot(dx, dy) > 145) move(room, dx, dy, delta);
            else face(player);
            return;
        }
        wait -= delta;
        if (wait > 0) {
            interacting = reachedTerminal;
            return;
        }
        if (target == null) {
            if (role == 3 && !decoys.isEmpty()) {
                var terminal = decoys.get(terminalIndex++ % decoys.size());
                target = new Point(terminal.x() - width / 2, terminal.y() - height + 18);
            } else if (role == 4) {
                // Face the wallpaper at either end of the expanded wings.
                boolean left = pose.x() > room.getWidth() * Room.TILE_SIZE / 2.0;
                target = new Point(left ? 72 : 1350, random.nextInt(180, 730));
            } else {
                target = new Point(random.nextInt(80, 1370), random.nextInt(145, 745));
            }
        }
        boolean arrived = Math.hypot(target.x - pose.x(), target.y - pose.y()) < 8;
        if (arrived || !move(room, target.x - pose.x(), target.y - pose.y(), delta)) {
            pose = new Pose(pose.x(), pose.y(), role == 4 ? pose.x() < 700 : pose.left(), false);
            target = null;
            reachedTerminal = arrived && role == 3 && !decoys.isEmpty();
            wait = reachedTerminal ? 1.7 : role == 4 ? 3 : 0.35;
        }
    }

    private boolean move(Room room, double dx, double dy, double delta) {
        double length = Math.hypot(dx, dy);
        if (length < 1) return false;
        double step = Math.min(length, 100 * delta);
        double x = pose.x();
        double y = pose.y();
        double sx = dx / length * step;
        double sy = dy / length * step;
        if (fits(room, x + sx, y)) x += sx;
        if (fits(room, x, y + sy)) y += sy;
        boolean moving = x != pose.x() || y != pose.y();
        pose = new Pose(x, y, sx == 0 ? pose.left() : sx < 0, moving);
        return moving;
    }

    private boolean fits(Room room, double x, double y) {
        return !room.checkCollision(new Rectangle((int) x + 15, (int) y + 20, 30, 40));
    }

    void face(Player player) {
        pose = new Pose(pose.x(), pose.y(), player.getCenterX() < pose.x() + width / 2.0, false);
        interacting = false;
    }

    public Pose pose() { return pose; }
    public boolean interacting() { return interacting; }
}
