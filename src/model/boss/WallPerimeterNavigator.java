package model.boss;

import map.Room;
import map.TileType;

import java.awt.Rectangle;

/**
 * Geometric navigation helper for wall-stalking bosses: computes walkable
 * interior perimeter bounds, perimeter arc parameterization, shortest-arc
 * sliding, room centers, and line-of-sight wall intersection tests.
 */
public final class WallPerimeterNavigator {

    /** Axis-aligned walkable perimeter rectangle `{minX, maxX, minY, maxY}` for an entity size. */
    public record Bounds(double minX, double maxX, double minY, double maxY) {
        public double width() {
            return maxX - minX;
        }

        public double height() {
            return maxY - minY;
        }

        public double perimeter() {
            return 2.0 * (width() + height());
        }

        public double centerX() {
            return (minX + maxX) / 2.0;
        }

        public double centerY() {
            return (minY + maxY) / 2.0;
        }
    }

    /** Integer cardinal unit direction toward the nearest surrounding wall. */
    public record CardinalDir(int dx, int dy) {
    }

    private WallPerimeterNavigator() {
    }

    /** Computes the walkable perimeter bounds inside {@code room} for an entity of dimensions {@code entityW x entityH}. */
    public static Bounds getWalkableBounds(Room room, double fallbackX, double fallbackY,
                                         int entityW, int entityH) {
        if (room == null) {
            return new Bounds(fallbackX, fallbackX, fallbackY, fallbackY);
        }

        int w = room.getWidth();
        int h = room.getHeight();
        int padX = room.getPadX();
        int padY = room.getPadY();

        int minTx = Integer.MAX_VALUE;
        int maxTx = Integer.MIN_VALUE;
        int minTy = Integer.MAX_VALUE;
        int maxTy = Integer.MIN_VALUE;

        for (int tx = padX; tx < w - padX; tx++) {
            for (int ty = padY; ty < h - padY; ty++) {
                if (room.getTile(tx, ty) == TileType.FLOOR) {
                    if (tx < minTx) minTx = tx;
                    if (tx > maxTx) maxTx = tx;
                    if (ty < minTy) minTy = ty;
                    if (ty > maxTy) maxTy = ty;
                }
            }
        }

        if (minTx > maxTx || minTy > maxTy) {
            return new Bounds(fallbackX, fallbackX, fallbackY, fallbackY);
        }

        double minX = minTx * Room.TILE_SIZE;
        double maxX = Math.max(minX, (maxTx + 1) * Room.TILE_SIZE - entityW);
        double minY = minTy * Room.TILE_SIZE;
        double maxY = Math.max(minY, (maxTy + 1) * Room.TILE_SIZE - entityH);
        return new Bounds(minX, maxX, minY, maxY);
    }

    /** Maps a 2D position onto the clockwise perimeter coordinate in {@code [0, perimeter)}. */
    public static double positionToPerimeter(double x, double y, Bounds b) {
        double boxW = b.width();
        double boxH = b.height();
        double cx = Math.max(b.minX(), Math.min(b.maxX(), x));
        double cy = Math.max(b.minY(), Math.min(b.maxY(), y));

        double dTop = cy - b.minY();
        double dBot = b.maxY() - cy;
        double dLeft = cx - b.minX();
        double dRight = b.maxX() - cx;

        double minDist = Math.min(Math.min(dTop, dBot), Math.min(dLeft, dRight));
        if (minDist == dTop) return cx - b.minX();
        if (minDist == dRight) return boxW + (cy - b.minY());
        if (minDist == dBot) return boxW + boxH + (b.maxX() - cx);
        return 2.0 * boxW + boxH + (b.maxY() - cy);
    }

    /** Converts a perimeter coordinate back into a 2D {@code {x, y}} position on {@code b}. */
    public static double[] perimeterToPosition(double p, Bounds b) {
        double boxW = b.width();
        double boxH = b.height();

        if (p <= boxW) {
            return new double[]{b.minX() + p, b.minY()};
        } else if (p <= boxW + boxH) {
            return new double[]{b.maxX(), b.minY() + (p - boxW)};
        } else if (p <= 2.0 * boxW + boxH) {
            return new double[]{b.maxX() - (p - boxW - boxH), b.maxY()};
        } else {
            return new double[]{b.minX(), b.maxY() - (p - 2.0 * boxW - boxH)};
        }
    }

    /** Computes signed shortest wrapped perimeter delta from {@code fromP} to {@code toP}. */
    public static double shortestWrappedDelta(double fromP, double toP, double perimeter) {
        double diff = toP - fromP;
        if (diff > perimeter / 2.0) diff -= perimeter;
        if (diff < -perimeter / 2.0) diff += perimeter;
        return diff;
    }

    /** Advances {@code currentP} toward {@code targetP} along the shortest perimeter arc, wrapped to {@code [0, perimeter)}. */
    public static double advanceAlongPerimeter(double currentP, double diff, double maxStep, double perimeter) {
        double step = Math.signum(diff) * Math.min(Math.abs(diff), maxStep);
        return ((currentP + step) % perimeter + perimeter) % perimeter;
    }

    /** Finds the cardinal direction toward the nearest solid wall tile or prop from {@code (x, y)}. */
    public static CardinalDir findNearestWallDirection(double x, double y, int entityW, int entityH, Room room) {
        if (room == null) {
            return new CardinalDir(-1, 0);
        }
        int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        int bestDx = -1;
        int bestDy = 0;
        int minSteps = Integer.MAX_VALUE;

        for (int[] d : dirs) {
            for (int step = 1; step <= 15; step++) {
                double testX = x + d[0] * step * 16;
                double testY = y + d[1] * step * 16;
                if (room.checkCollision(new Rectangle((int) testX, (int) testY, entityW, entityH))) {
                    if (step < minSteps) {
                        minSteps = step;
                        bestDx = d[0];
                        bestDy = d[1];
                    }
                    break;
                }
            }
        }
        return new CardinalDir(bestDx, bestDy);
    }

    /** Returns {@code true} if an 8px-stepped segment between two points intersects any solid tile/prop in {@code room}. */
    public static boolean hasWallBetween(double x1, double y1, double x2, double y2, Room room) {
        if (room == null) {
            return false;
        }
        double dist = Math.hypot(x2 - x1, y2 - y1);
        int steps = (int) (dist / 8.0);
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            double px = x1 + (x2 - x1) * t;
            double py = y1 + (y2 - y1) * t;
            if (room.checkCollision(new Rectangle((int) px - 4, (int) py - 4, 8, 8))) {
                return true;
            }
        }
        return false;
    }

    /** Traces from {@code (startX, startY)} to {@code (targetX, targetY)} to locate where a wall-piercing arm emerges. */
    public static double[] findWallEmergencePoint(double startX, double startY,
                                                  double targetX, double targetY, Room room) {
        double armX = startX;
        double armY = startY;
        if (room == null) {
            return new double[]{armX, armY};
        }
        double dist = Math.hypot(targetX - startX, targetY - startY);
        int steps = (int) (dist / 8.0);
        boolean passedThroughWall = false;

        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double px = startX + (targetX - startX) * t;
            double py = startY + (targetY - startY) * t;
            Rectangle probe = new Rectangle((int) px - 4, (int) py - 4, 8, 8);
            if (room.checkCollision(probe)) {
                passedThroughWall = true;
                armX = px;
                armY = py;
            } else if (passedThroughWall) {
                armX = px;
                armY = py;
                break;
            }
        }
        return new double[]{armX, armY};
    }
}
