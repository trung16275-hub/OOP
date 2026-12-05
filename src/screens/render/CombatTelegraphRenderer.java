package screens.render;

import map.Room;
import model.CombatTelegraph;
import model.Enemy;
import model.player.Player;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;

/** Renders world-space attack windup telegraphs and struggle bars via polymorphic descriptors. */
public final class CombatTelegraphRenderer {

    public void render(Graphics2D g2, Room room, Player player) {
        if (room == null) {
            return;
        }
        Graphics2D tg = (Graphics2D) g2.create();
        try {
            tg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (Enemy enemy : room.getEnemies()) {
                if (enemy == null || enemy.isDead()) {
                    continue;
                }
                for (CombatTelegraph telegraph : enemy.getTelegraphs()) {
                    switch (telegraph) {
                        case CombatTelegraph.Line line -> renderLineTelegraph(tg, line);
                        case CombatTelegraph.Circle circle -> renderCircleTelegraph(tg, circle);
                        case CombatTelegraph.Tether tether -> renderTetherTelegraph(tg, tether);
                        case CombatTelegraph.GrabStruggle struggle -> {
                            if (player != null && !player.isDead()) {
                                renderGrabStruggleBar(tg, player, struggle);
                            }
                        }
                        case CombatTelegraph.Cone cone -> renderConeTelegraph(tg, cone);
                    }
                }
            }
        } finally {
            tg.dispose();
        }
    }

    private static void renderLineTelegraph(Graphics2D tg, CombatTelegraph.Line line) {
        double angle = Math.atan2(line.dirY(), line.dirX());
        Graphics2D laneG = (Graphics2D) tg.create();
        try {
            laneG.translate(line.startX(), line.startY());
            laneG.rotate(angle);
            int halfW = line.halfWidth();
            int len = (int) Math.round(line.length());
            int fillLen = (int) Math.round(line.length() * line.progress());
            laneG.setColor(new Color(235, 70, 45, 55));
            laneG.fillRect(0, -halfW, len, halfW * 2);
            laneG.setColor(new Color(255, 165, 65, 115));
            laneG.fillRect(0, -halfW, fillLen, halfW * 2);
            laneG.setColor(new Color(255, 215, 110, 210));
            laneG.setStroke(new BasicStroke(2.2f));
            laneG.drawRect(0, -halfW, len, halfW * 2);
        } finally {
            laneG.dispose();
        }
    }

    private static void renderCircleTelegraph(Graphics2D tg, CombatTelegraph.Circle circle) {
        int outerR = (int) Math.round(circle.radius());
        int innerR = (int) Math.round(circle.radius() * circle.progress());
        double cx = circle.centerX();
        double cy = circle.centerY();

        if (circle.acidStyle()) {
            tg.setColor(new Color(107, 255, 59, 42));
            tg.fillOval((int) (cx - outerR), (int) (cy - outerR), outerR * 2, outerR * 2);
            tg.setColor(new Color(107, 255, 59, 105));
            tg.fillOval((int) (cx - innerR), (int) (cy - innerR), innerR * 2, innerR * 2);
            tg.setColor(new Color(170, 255, 110, 225));
        } else {
            tg.setColor(new Color(235, 70, 45, 45));
            tg.fillOval((int) (cx - outerR), (int) (cy - outerR), outerR * 2, outerR * 2);
            tg.setColor(new Color(255, 145, 50, 50));
            tg.fillOval((int) (cx - innerR), (int) (cy - innerR), innerR * 2, innerR * 2);
            tg.setColor(new Color(255, 195, 75, 210));
        }
        tg.setStroke(new BasicStroke(2.5f));
        tg.drawOval((int) (cx - outerR), (int) (cy - outerR), outerR * 2, outerR * 2);
    }

    private static void renderTetherTelegraph(Graphics2D tg, CombatTelegraph.Tether tether) {
        double sx = tether.startX();
        double sy = tether.startY();
        int r = (int) Math.round(14 + 12 * tether.progress());

        tg.setColor(new Color(220, 45, 55, 175));
        tg.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                0f, new float[]{6f, 6f}, 0f));
        tg.drawLine((int) sx, (int) sy, (int) tether.targetX(), (int) tether.targetY());
        tg.setStroke(new BasicStroke(2.5f));
        tg.setColor(new Color(255, 65, 75, 110));
        tg.fillOval((int) (sx - r), (int) (sy - r), r * 2, r * 2);
        tg.setColor(new Color(255, 120, 120, 230));
        tg.drawOval((int) (sx - r), (int) (sy - r), r * 2, r * 2);
    }

    private static void renderGrabStruggleBar(Graphics2D tg, Player player, CombatTelegraph.GrabStruggle struggle) {
        int barW = 204;
        int barH = 10;
        int bx = (int) Math.round(player.getCenterX() - barW / 2.0);
        int by = (int) Math.round(player.getY() - 28);
        double ratio = struggle.progress() / (double) Math.max(1, struggle.required());

        tg.setColor(new Color(15, 12, 16, 215));
        tg.fillRoundRect(bx - 6, by - 18, barW + 12, barH + 22, 6, 6);
        tg.setColor(new Color(255, 95, 95));
        tg.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        tg.drawString("NHẤN LIÊN TỤC [SPACE] / [E] (" + struggle.progress() + "/" + struggle.required() + ")",
                bx, by - 4);
        tg.setColor(new Color(60, 25, 30));
        tg.fillRect(bx, by, barW, barH);
        tg.setColor(new Color(90, 235, 145));
        tg.fillRect(bx, by, (int) Math.round(barW * ratio), barH);
        tg.setColor(new Color(230, 230, 230, 180));
        tg.drawRect(bx, by, barW, barH);
    }

    private static void renderConeTelegraph(Graphics2D tg, CombatTelegraph.Cone cone) {
        double cx = cone.centerX();
        double cy = cone.centerY();
        double r = cone.range();
        double centerDeg = -Math.toDegrees(Math.atan2(cone.dirY(), cone.dirX()));
        double halfDeg = Math.toDegrees(cone.halfAngleRad());
        Arc2D.Double arc = new Arc2D.Double(cx - r, cy - r, r * 2, r * 2,
                centerDeg - halfDeg, halfDeg * 2, Arc2D.PIE);
        int alpha = (int) Math.round(50 + 85 * cone.progress());
        tg.setColor(new Color(255, 175, 85, alpha));
        tg.fill(arc);
        tg.setColor(new Color(255, 225, 160, 195));
        tg.setStroke(new BasicStroke(1.8f));
        tg.draw(arc);
    }
}
