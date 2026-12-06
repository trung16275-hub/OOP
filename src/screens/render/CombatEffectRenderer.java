package screens.render;

import map.Room;
import model.combatant.CombatTelegraph;
import model.combatant.enemy.Enemy;
import model.combatant.RoomEffect;
import model.combatant.enemy.boss.Boss4;
import model.combatant.enemy.creep.ScaldHound;
import model.combatant.player.Player;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.Arc2D;
import java.util.List;

/** Draws combat effects, attack warnings and Duller's grab prompt. */
final class CombatEffectRenderer {
    void renderRoomEffects(Graphics2D g2, List<RoomEffect> roomEffects) {
        if (roomEffects == null) return;
        for (RoomEffect effect : roomEffects) {
            if (effect == null || effect.isExpired()) continue;
            Graphics2D graphics = (Graphics2D) g2.create();
            try {
                effect.render(graphics);
            } finally {
                graphics.dispose();
            }
        }
    }

    void renderCombatTelegraphs(Graphics2D g2, Room room) {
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
                    }
                }
                if (enemy instanceof ScaldHound hound && hound.isTelegraphingSteam()) {
                    renderScaldHoundTelegraph(tg, hound);
                }
            }
        } finally {
            tg.dispose();
        }
    }

    private static void renderTetherTelegraph(Graphics2D tg, CombatTelegraph.Tether tether) {
        double sx = tether.startX();
        double sy = tether.startY();
        double tx = tether.targetX();
        double ty = tether.targetY();
        double progress = tether.progress();
        int r = (int) Math.round(14 + 12 * progress);

        tg.setColor(new Color(220, 45, 55, 175));
        tg.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                0f, new float[]{6f, 6f}, 0f));
        tg.drawLine((int) sx, (int) sy, (int) tx, (int) ty);
        tg.setStroke(new BasicStroke(2.5f));
        tg.setColor(new Color(255, 65, 75, 110));
        tg.fillOval((int) (sx - r), (int) (sy - r), r * 2, r * 2);
        tg.setColor(new Color(255, 120, 120, 230));
        tg.drawOval((int) (sx - r), (int) (sy - r), r * 2, r * 2);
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

    void renderDullerStruggle(Graphics2D g2, Room room, Player player) {
        if (player == null || player.isDead() || !player.isGrabbed()) return;
        for (Enemy enemy : room.getEnemies()) {
            if (enemy instanceof Boss4 duller && duller.isGrabbingPlayer()) {
                drawDullerStruggle(g2, duller, player);
                return;
            }
        }
    }

    private static void drawDullerStruggle(Graphics2D g2, Boss4 duller, Player player) {
        Graphics2D tg = (Graphics2D) g2.create();
        try {
            int barW = 166;
            int barH = 10;
            int bx = (int) Math.round(player.getCenterX() - barW / 2.0);
            int by = (int) Math.round(player.getY() - 28);
            double ratio = duller.getStruggleProgress() / (double) duller.getStruggleRequired();

            tg.setColor(new Color(15, 12, 16, 210));
            tg.fillRoundRect(bx - 4, by - 18, barW + 8, barH + 22, 6, 6);
            tg.setColor(new Color(255, 95, 95));
            tg.setFont(new Font("SansSerif", Font.BOLD, 11));
            String prompt = "Bấm SPACE / E   " + duller.getStruggleProgress() + "/" + duller.getStruggleRequired();
            tg.drawString(prompt, bx, by - 4);
            tg.setColor(new Color(60, 25, 30));
            tg.fillRect(bx, by, barW, barH);
            tg.setColor(new Color(90, 235, 145));
            tg.fillRect(bx, by, (int) Math.round(barW * ratio), barH);
            tg.setColor(new Color(230, 230, 230, 180));
            tg.drawRect(bx, by, barW, barH);
        } finally {
            tg.dispose();
        }
    }

    private void renderScaldHoundTelegraph(Graphics2D tg, ScaldHound hound) {
        double cx = hound.getCenterX();
        double cy = hound.getCenterY();
        double r = ScaldHound.STEAM_CONE_RANGE;
        double centerDeg = -Math.toDegrees(Math.atan2(hound.getSteamDirY(), hound.getSteamDirX()));
        double halfDeg = Math.toDegrees(ScaldHound.STEAM_CONE_HALF_ANGLE_RAD);
        Arc2D.Double cone = new Arc2D.Double(cx - r, cy - r, r * 2, r * 2,
                centerDeg - halfDeg, halfDeg * 2, Arc2D.PIE);
        int alpha = (int) Math.round(50 + 85 * hound.getSteamTelegraphProgress());
        tg.setColor(new Color(255, 175, 85, alpha));
        tg.fill(cone);
        tg.setColor(new Color(255, 225, 160, 195));
        tg.setStroke(new BasicStroke(1.8f));
        tg.draw(cone);
    }

    void renderBoss4SafeZone(Graphics2D g2, Boss4 b4) {
        if (!b4.isSafeZoneActive()) return;
        Color oldColor = g2.getColor();
        int r = (int) b4.getSafeZoneRadius();
        g2.setColor(new Color(100, 200, 255, 55));
        g2.fillOval((int) b4.getSafeZoneX() - r, (int) b4.getSafeZoneY() - r, r * 2, r * 2);
        g2.setColor(oldColor);
    }

    void renderBoss4ExposedRing(Graphics2D g2, Boss4 b4) {
        if (!b4.isExposed()) {
            return;
        }
        Graphics2D ringG = (Graphics2D) g2.create();
        try {
            ringG.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 90.0);
            int cx = (int) Math.round(b4.getCenterX());
            int footY = (int) Math.round(b4.getY() + b4.getHeight() - 10);
            int rx = (int) Math.round(36 + 5 * pulse);
            int ry = (int) Math.round(16 + 3 * pulse);
            ringG.setColor(new Color(255, 215, 70, 65));
            ringG.fillOval(cx - rx - 4, footY - ry - 4, (rx + 4) * 2, (ry + 4) * 2);
            ringG.setColor(new Color(255, 224, 95, 235));
            ringG.setStroke(new BasicStroke(3.0f));
            ringG.drawOval(cx - rx, footY - ry, rx * 2, ry * 2);
            ringG.setColor(new Color(255, 248, 190, 210));
            ringG.setStroke(new BasicStroke(1.4f));
            ringG.drawOval(cx - rx + 5, footY - ry + 3, (rx - 5) * 2, (ry - 3) * 2);
        } finally {
            ringG.dispose();
        }
    }

    void renderBoss4WallShadow(Graphics2D g2, Boss4 b4) {
        Color oldColor = g2.getColor();
        int cx = (int) b4.getCenterX();
        int cy = (int) b4.getCenterY();
        int r = 24 + (int) (Math.sin(System.currentTimeMillis() / 120.0) * 5);
        g2.setColor(new Color(15, 10, 25, 150));
        g2.fillOval(cx - r, cy - r, r * 2, r * 2);
        g2.setColor(new Color(90, 20, 40, 180));
        g2.drawOval(cx - r, cy - r, r * 2, r * 2);
        g2.setColor(oldColor);
    }

    void renderBoss4Arm(Graphics2D g2, Boss4 b4) {
        if (!b4.isArmActive()) return;
        Stroke oldStroke = g2.getStroke();
        Color oldColor = g2.getColor();
        int sx = (int) b4.getArmStartX();
        int sy = (int) b4.getArmStartY();
        int ex = (int) b4.getArmEndX();
        int ey = (int) b4.getArmEndY();
        g2.setColor(new Color(140, 40, 60, 180));
        g2.setStroke(new BasicStroke(12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(sx, sy, ex, ey);
        g2.setColor(new Color(25, 20, 35));
        g2.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(sx, sy, ex, ey);
        g2.fillOval(ex - 10, ey - 10, 20, 20);
        g2.setStroke(oldStroke);
        g2.setColor(oldColor);
    }
}
