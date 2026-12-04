package screens.render;

import game.MainGame;
import map.Room;
import model.Combatant;
import model.Enemy;
import model.boss.Boss4;
import model.player.Player;
import model.weapon.melee.Bat;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Ellipse2D;

/** Optional combat debug overlay rendering detection ranges, enemy hitboxes, player boxes, and melee arcs. */
public final class CombatDebugRenderer {
    private static final boolean SHOW_COMBAT_DEBUG = false;

    public void render(Graphics2D g2, Room room, Player player, int camX, int camY, boolean blackout) {
        if (!SHOW_COMBAT_DEBUG || blackout || room == null) {
            return;
        }
        for (Enemy enemy : room.getEnemies()) {
            if (enemy != null && !enemy.isDead()
                    && !(enemy instanceof Boss4 boss4 && boss4.isSubmergedInWall())) {
                renderDetectionRange(g2, enemy, enemy.getDetectionRange(),
                        new Color(0, 255, 0, 12), new Color(0, 255, 0, 190), camX, camY);
            }
        }
        for (Enemy enemy : room.getEnemies()) {
            if (enemy != null && !enemy.isDead()
                    && !(enemy instanceof Boss4 boss4 && boss4.isSubmergedInWall())) {
                renderHitbox(g2, enemy);
            }
        }
        if (player != null && !player.isDead()) {
            renderPlayerHitboxes(g2, player);
            renderBatHitbox(g2, player);
        }
    }

    private static void renderHitbox(Graphics2D g2, Enemy enemy) {
        double radius = enemy.getHitboxRadius();
        double diameter = radius * 2;
        double centerX = enemy.getCenterX();
        double centerY = enemy.getCenterY();
        Ellipse2D hitbox = new Ellipse2D.Double(
                centerX - radius, centerY - radius, diameter, diameter);

        Graphics2D debug = (Graphics2D) g2.create();
        try {
            debug.setColor(new Color(255, 230, 0, 28));
            debug.fill(hitbox);
            debug.setColor(Color.YELLOW);
            debug.setStroke(new BasicStroke(2f));
            debug.draw(hitbox);
        } finally {
            debug.dispose();
        }
    }

    private static void renderPlayerHitboxes(Graphics2D g2, Player player) {
        Graphics2D debug = (Graphics2D) g2.create();
        try {
            Rectangle movementBounds = player.getMovementBounds();
            Rectangle hurtBounds = player.getHurtBounds();

            debug.setStroke(new BasicStroke(2f));
            debug.setColor(new Color(52, 220, 255, 210));
            debug.draw(movementBounds);
            debug.setColor(new Color(255, 80, 80, 220));
            debug.draw(hurtBounds);
        } finally {
            debug.dispose();
        }
    }

    private static void renderBatHitbox(Graphics2D g2, Player player) {
        if (!(player.getCurrentWeapon() instanceof Bat bat)) {
            return;
        }
        Rectangle hitbox = bat.getHitbox(player);
        Graphics2D debug = (Graphics2D) g2.create();
        try {
            if (player.isAttacking()) {
                debug.setColor(new Color(255, 150, 40, 50));
                debug.fill(hitbox);
            }
            debug.setColor(new Color(255, 150, 40, 230));
            debug.setStroke(new BasicStroke(2f));
            debug.draw(hitbox);
        } finally {
            debug.dispose();
        }
    }

    private static void renderDetectionRange(Graphics2D g2, Combatant combatant, double range,
                                             Color fillColor, Color outlineColor, int camX, int camY) {
        if (Double.isNaN(range) || range < 0) {
            return;
        }

        Graphics2D debug = (Graphics2D) g2.create();
        try {
            debug.setStroke(new BasicStroke(2f));
            if (Double.isInfinite(range)) {
                Rectangle viewport = new Rectangle(
                        camX, camY, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
                debug.setColor(fillColor);
                debug.fillRect(viewport.x, viewport.y, viewport.width, viewport.height);
                debug.setColor(outlineColor);
                debug.drawRect(viewport.x + 1, viewport.y + 1,
                        Math.max(0, viewport.width - 3), Math.max(0, viewport.height - 3));
                return;
            }

            double centerX = combatant.getCenterX();
            double centerY = combatant.getCenterY();
            double diameter = range * 2;
            Ellipse2D detectionArea = new Ellipse2D.Double(
                    centerX - range, centerY - range, diameter, diameter);
            debug.setColor(fillColor);
            debug.fill(detectionArea);
            debug.setColor(outlineColor);
            debug.draw(detectionArea);
        } finally {
            debug.dispose();
        }
    }
}
