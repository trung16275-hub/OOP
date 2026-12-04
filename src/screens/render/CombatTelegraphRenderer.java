package screens.render;

import map.Room;
import model.Enemy;
import model.boss.Boss1;
import model.boss.Boss4;
import model.boss.boss2.Boss2;
import model.creep.ScaldHound;
import model.player.Player;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;

/** Renders world-space attack windup telegraphs and struggle bars for bosses and creeps. */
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
                if (enemy instanceof Boss1 b1) {
                    renderBoss1Telegraph(tg, b1);
                } else if (enemy instanceof Boss2 b2) {
                    renderBoss2Telegraph(tg, b2);
                } else if (enemy instanceof Boss4 b4) {
                    renderBoss4Telegraph(tg, b4, player);
                } else if (enemy instanceof ScaldHound hound && hound.isTelegraphingSteam()) {
                    renderScaldHoundTelegraph(tg, hound);
                }
            }
        } finally {
            tg.dispose();
        }
    }

    private static void renderBoss1Telegraph(Graphics2D tg, Boss1 b1) {
        double cx = b1.getCenterX();
        double cy = b1.getCenterY();
        if (b1.isDashWindup()) {
            double progress = b1.getWindupProgress();
            double dirX = b1.getLockedDirX();
            double dirY = b1.getLockedDirY();
            double len = b1.getDashPreviewLength();
            double angle = Math.atan2(dirY, dirX);
            Graphics2D laneG = (Graphics2D) tg.create();
            try {
                laneG.translate(cx, cy);
                laneG.rotate(angle);
                int halfW = 26;
                int fillLen = (int) Math.round(len * progress);
                laneG.setColor(new Color(235, 70, 45, 55));
                laneG.fillRect(0, -halfW, (int) len, halfW * 2);
                laneG.setColor(new Color(255, 165, 65, 115));
                laneG.fillRect(0, -halfW, fillLen, halfW * 2);
                laneG.setColor(new Color(255, 215, 110, 210));
                laneG.setStroke(new BasicStroke(2.2f));
                laneG.drawRect(0, -halfW, (int) len, halfW * 2);
            } finally {
                laneG.dispose();
            }
        } else if (b1.isLungeWindup()) {
            double progress = b1.getWindupProgress();
            int radius = 105;
            int innerR = (int) Math.round(radius * progress);
            tg.setColor(new Color(255, 145, 50, 50));
            tg.fillOval((int) (cx - innerR), (int) (cy - innerR), innerR * 2, innerR * 2);
            tg.setColor(new Color(255, 195, 75, 210));
            tg.setStroke(new BasicStroke(2.5f));
            tg.drawOval((int) (cx - radius), (int) (cy - radius), radius * 2, radius * 2);
        }
    }

    private static void renderBoss2Telegraph(Graphics2D tg, Boss2 b2) {
        if (!b2.isExplosionCharging()) {
            return;
        }
        double cx = b2.getCenterX();
        double cy = b2.getCenterY();
        double radius = b2.getExplosionRadius();
        double progress = b2.getExplosionChargeProgress();
        int outerR = (int) Math.round(radius);
        int innerR = (int) Math.round(radius * progress);

        tg.setColor(new Color(107, 255, 59, 42));
        tg.fillOval((int) (cx - outerR), (int) (cy - outerR), outerR * 2, outerR * 2);
        tg.setColor(new Color(107, 255, 59, 105));
        tg.fillOval((int) (cx - innerR), (int) (cy - innerR), innerR * 2, innerR * 2);
        tg.setColor(new Color(170, 255, 110, 225));
        tg.setStroke(new BasicStroke(2.5f));
        tg.drawOval((int) (cx - outerR), (int) (cy - outerR), outerR * 2, outerR * 2);
    }

    private static void renderBoss4Telegraph(Graphics2D tg, Boss4 b4, Player player) {
        if (b4.isSnatchTelegraphing()) {
            double sx = b4.getArmStartX();
            double sy = b4.getArmStartY();
            double tx = b4.getTargetX();
            double ty = b4.getTargetY();
            double progress = b4.getSnatchTelegraphProgress();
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

        if (b4.isGrabbingPlayer() && player != null && !player.isDead()) {
            int barW = 140;
            int barH = 10;
            int bx = (int) Math.round(player.getCenterX() - barW / 2.0);
            int by = (int) Math.round(player.getY() - 28);
            double ratio = b4.getStruggleProgress() / (double) Math.max(1, b4.getStruggleRequired());

            tg.setColor(new Color(15, 12, 16, 210));
            tg.fillRoundRect(bx - 4, by - 18, barW + 8, barH + 22, 6, 6);
            tg.setColor(new Color(255, 95, 95));
            tg.setFont(new Font("SansSerif", Font.BOLD, 11));
            tg.drawString("MASH [SPACE] / [E] (" + b4.getStruggleProgress() + "/" + b4.getStruggleRequired() + ")",
                    bx, by - 4);
            tg.setColor(new Color(60, 25, 30));
            tg.fillRect(bx, by, barW, barH);
            tg.setColor(new Color(90, 235, 145));
            tg.fillRect(bx, by, (int) Math.round(barW * ratio), barH);
            tg.setColor(new Color(230, 230, 230, 180));
            tg.drawRect(bx, by, barW, barH);
        }
    }

    private static void renderScaldHoundTelegraph(Graphics2D tg, ScaldHound hound) {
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
}
