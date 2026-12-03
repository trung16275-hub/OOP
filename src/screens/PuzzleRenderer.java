package screens;

import game.MainGame;
import model.player.Player;
import model.puzzle.PasswordPuzzle;
import model.puzzle.RoomCorruptionController;
import model.puzzle.SafeZone;
import model.puzzle.Smiler;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

final class PuzzleRenderer {
    private static final Font CLUE_FONT = new Font(Font.SERIF, Font.BOLD | Font.ITALIC, 20);
    private static final Font TERMINAL_FONT = new Font(Font.MONOSPACED, Font.BOLD, 11);
    private static final Color INK = new Color(66, 34, 22);
    private static final Color DECAYED_INK = new Color(118, 37, 26);
    private static final RadialGradientPaint EYE_HALO = new RadialGradientPaint(0, 0, 10,
            new float[]{0, 1}, new Color[]{new Color(250, 255, 244, 138), new Color(250, 255, 244, 0)});

    void renderRoomDetails(Graphics2D graphics, PasswordPuzzle puzzle) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            PasswordPuzzle.Terminal terminal = puzzle.terminal();
            int x = terminal.x();
            int y = terminal.y();
            g.setColor(new Color(30, 32, 28));
            g.fillRect(x - 18, y - 15, 36, 26);
            g.setColor(new Color(81, 84, 69));
            g.drawRect(x - 18, y - 15, 36, 26);
            g.setColor(new Color(8, 22, 12));
            g.fillRect(x - 13, y - 11, 26, 12);
            g.setColor(new Color(164, 215, 150));
            for (int i = 0; i < 4; i++) g.fillRect(x - 10 + 6 * i, y - 5, 3, 1);
            for (int i = 0; i < 6; i++) g.fillRect(x - 9 + 7 * (i % 3), y + 3 + (i / 3) * 4, 3, 2);
            String message = puzzle.corruption().message();
            if (!message.isEmpty()) {
                g.setFont(TERMINAL_FONT);
                g.drawString(message, x - g.getFontMetrics().stringWidth(message) / 2, y - 20);
            }

            if (puzzle.warning()) {
                renderClues(g, puzzle);
            }
        } finally {
            g.dispose();
        }
    }

    private void renderClues(Graphics2D graphics, PasswordPuzzle puzzle) {
        float alpha = Math.min(1, puzzle.darkness() * 3);
        if (alpha <= 0) return;
        boolean decayed = puzzle.corruption().showDecay();
        boolean flicker = puzzle.corruption().event() == RoomCorruptionController.Event.CLUE;
        for (PasswordPuzzle.Clue clue : puzzle.clues()) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.translate(clue.x(), clue.y());
                g.rotate(-0.065 + (decayed ? Math.sin(clue.x()) * 0.045 : 0));
                if (decayed) g.shear(flicker ? Math.sin(puzzle.time() * 38) * 0.32 : 0.13, 0);
                g.setComposite(AlphaComposite.SrcOver.derive(flicker ? alpha * 0.6f : alpha));
                g.setFont(CLUE_FONT);
                g.setColor(decayed ? DECAYED_INK : INK);
                g.drawString(clue.text(), -g.getFontMetrics().stringWidth(clue.text()) / 2, 0);
            } finally {
                g.dispose();
            }
        }
    }

    void renderEntity(Graphics2D graphics, PasswordPuzzle puzzle, Player player, int camX, int camY) {
        Smiler smiler = puzzle.smiler();
        Rectangle feet = player.getMovementBounds();
        double playerX = feet.getCenterX() - camX;
        double playerY = feet.getCenterY() - camY;
        if (smiler.state() != Smiler.State.HIDDEN) {
            double side = playerX < MainGame.WINDOW_WIDTH / 2.0 ? 1 : -1;
            double exposure = smiler.exposure();
            double approach = Math.max(0, Math.min(1, (exposure - 0.5) / 1.5));
            double x = playerX + side * (225 - 210 * approach);
            double y = Math.max(28, playerY - 80 - 12 * approach);
            if (exposure == 0) {
                SafeZone zone = puzzle.safeZone();
                double left = Math.max(36, playerX - 235);
                double right = Math.min(MainGame.WINDOW_WIDTH - 36, playerX + 235);
                x = zone == null || Math.abs(left + camX - zone.x()) > Math.abs(right + camX - zone.x())
                        ? left : right;
                y = Math.max(36, Math.min(MainGame.WINDOW_HEIGHT - 36, playerY - 100));
            }
            double scale = 0.48 + 4 * Math.pow(Math.max(0, Math.min(1, (exposure - 0.75) / 1.25)), 2);
            drawFace(graphics, x, y, scale, (float) (0.58 + 0.42 * approach));
        } else if (!puzzle.completed()) {
            RoomCorruptionController.Event event = puzzle.corruption().event();
            if (event == RoomCorruptionController.Event.FACE) {
                PasswordPuzzle.Clue partition = puzzle.clues().get(0);
                drawFace(graphics, partition.x() + 53 - camX, partition.y() - 45 - camY, 0.43, 0.48f);
            } else if (event == RoomCorruptionController.Event.SHADOW) {
                PasswordPuzzle.Clue partition = puzzle.clues().get(2);
                drawShadow(graphics, partition.x() + 88 - camX, partition.y() - 80 - camY);
            }
        }
    }

    private void drawShadow(Graphics2D graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setPaint(new RadialGradientPaint(x, y + 14, 32, new float[]{0, 1},
                    new Color[]{new Color(0, 0, 0, 215), new Color(0, 0, 0, 0)}));
            g.fillOval(x - 15, y - 17, 30, 68);
        } finally {
            g.dispose();
        }
    }

    private void drawFace(Graphics2D graphics, double x, double y, double scale, float alpha) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(x, y);
            g.scale(scale, scale);
            g.setComposite(AlphaComposite.SrcOver.derive(alpha));
            for (int eye : new int[]{-14, 14}) {
                g.translate(eye, -5);
                g.setPaint(EYE_HALO);
                g.fillOval(-10, -10, 20, 20);
                g.setColor(new Color(250, 255, 244));
                g.fill(new Ellipse2D.Double(-3.2, -1.7, 6.4, 3.4));
                g.translate(-eye, 5);
            }
            Path2D mouth = new Path2D.Double();
            mouth.moveTo(-26, 7);
            mouth.curveTo(-10, 15, 11, 17, 26, 6);
            mouth.curveTo(18, 25, -12, 29, -26, 7);
            g.setColor(new Color(189, 198, 183));
            g.draw(mouth);
            g.clip(mouth);
            for (int i = 0; i < 11; i++) {
                int toothX = -25 + i * 5;
                int edge = 7 + (int) (8 * Math.sin(i * Math.PI / 10));
                g.setColor(new Color(225 + i % 3 * 9, 232 + i % 3 * 8, 221 + i % 3 * 8));
                g.fillPolygon(new int[]{toothX, toothX + 5, toothX + 4, toothX + 1},
                        new int[]{edge - 2, edge - 2, edge + 4 + i % 3, edge + 5}, 4);
                g.fillOval(toothX, edge + 7 + i % 2, 4, 6);
            }
        } finally {
            g.dispose();
        }
    }

    void renderScreenEffects(Graphics2D graphics, PasswordPuzzle puzzle, BufferedImage[] grainFrames) {
        int width = MainGame.WINDOW_WIDTH;
        int height = MainGame.WINDOW_HEIGHT;
        if (puzzle.corruption().blackoutScreen()) {
            graphics.setColor(Color.BLACK);
            graphics.fillRect(0, 0, width, height);
            return;
        }
        if (puzzle.warning()) {
            Graphics2D alert = (Graphics2D) graphics.create();
            try {
                alert.setFont(new Font(Font.MONOSPACED, Font.BOLD, 16));
                String message = "BLACKOUT IMMINENT  /  REACH THE LIGHT";
                int textWidth = alert.getFontMetrics().stringWidth(message);
                int x = (width - textWidth) / 2;
                alert.setColor(new Color(14, 10, 5, 213));
                alert.fillRect(x - 12, 18, textWidth + 24, 27);
                alert.setColor(new Color(255, 218, 150));
                alert.drawString(message, x, 37);
            } finally {
                alert.dispose();
            }
        }
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            double threat = Math.max(0, Math.min(1, (puzzle.smiler().exposure() - 1.5) / 0.5));
            boolean decay = puzzle.corruption().showDecay();
            if (decay || threat > 0) {
                g.setPaint(new RadialGradientPaint(width / 2f, height / 2f, width * 0.6f,
                        new float[]{0, 0.52f, 1}, new Color[]{new Color(0, 0, 0, 0),
                        new Color(0, 0, 0, 0), new Color(19, 7, 3,
                        (int) Math.min(255, (decay ? 100 : 0) + threat * 230))}));
                g.fillRect(0, 0, width, height);
            }
            if (grainFrames.length > 0 && (decay || puzzle.corruption().glitching())) {
                int frame = (int) (puzzle.time() * 20) % grainFrames.length;
                boolean glitch = puzzle.corruption().glitching();
                g.setComposite(AlphaComposite.SrcOver.derive(glitch ? 0.82f : 0.19f));
                g.drawImage(grainFrames[frame], glitch ? (frame % 2 == 0 ? -4 : 4) : 0,
                        0, width, height, null);
            }
        } finally {
            g.dispose();
        }
    }
}
