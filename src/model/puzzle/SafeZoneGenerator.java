package model.puzzle;

import game.MainGame;
import map.Room;
import model.player.Player;

import java.awt.Rectangle;
import java.util.Random;

final class SafeZoneGenerator {
    private static final int RADIUS = 68;
    private static final int FALLBACK_RADIUS = 60;
    private static final int OBSERVATION_RANGE = 240;
    private static final int RANDOM_ATTEMPTS = 96;

    SafeZone generate(Room room, Player player, double warningSeconds, Random random) {
        Rectangle feet = player.getMovementBounds();
        Rectangle viewport = room.viewport(player, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
        // Player speed is measured per game tick. Reserve one second to notice the light.
        double travel = player.getSpeed() * player.getMovementEffects().getSpeedMultiplier()
                * 50 * Math.max(0, warningSeconds - 1);
        for (int i = 0; i < RANDOM_ATTEMPTS; i++) {
            double angle = random.nextDouble(2 * Math.PI);
            double distance = random.nextDouble(RADIUS + 12.0, OBSERVATION_RANGE + 1.0);
            int x = (int) Math.round(feet.getCenterX() + Math.cos(angle) * distance);
            int y = (int) Math.round(feet.getCenterY() + Math.sin(angle) * distance);
            if (valid(room, feet, viewport, x, y, RADIUS, travel)) return new SafeZone(x, y, RADIUS, true);
        }

        SafeZone nearest = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        int startX = (int) feet.getCenterX() - OBSERVATION_RANGE;
        int startY = (int) feet.getCenterY() - OBSERVATION_RANGE;
        for (int y = startY; y <= startY + 2 * OBSERVATION_RANGE; y += 4) {
            for (int x = startX; x <= startX + 2 * OBSERVATION_RANGE; x += 4) {
                double distance = Math.hypot(x - feet.getCenterX(), y - feet.getCenterY());
                if (distance < bestDistance && valid(room, feet, viewport, x, y, FALLBACK_RADIUS, travel)) {
                    nearest = new SafeZone(x, y, FALLBACK_RADIUS, true);
                    bestDistance = distance;
                }
            }
        }
        return nearest;
    }

    private boolean valid(Room room, Rectangle feet, Rectangle viewport, int x, int y, int radius, double travel) {
        double dx = x - feet.getCenterX();
        double dy = y - feet.getCenterY();
        double distance = Math.hypot(dx, dy);
        if (distance < radius + 10 || distance > OBSERVATION_RANGE || distance - radius + 5 > travel) return false;
        Rectangle pool = new Rectangle(x - radius, y - radius, 2 * radius, 2 * radius);
        if (!viewport.contains(pool) || room.checkCollision(pool)) return false;
        // A clear sweep of the full player footprint proves both visibility and a traversable straight route.
        int steps = (int) Math.ceil(distance);
        Rectangle footprint = new Rectangle(feet);
        for (int i = 1; i <= steps; i++) {
            footprint.setLocation(feet.x + (int) Math.round(dx * i / steps),
                    feet.y + (int) Math.round(dy * i / steps));
            if (room.checkCollision(footprint)) return false;
        }
        return true;
    }
}

