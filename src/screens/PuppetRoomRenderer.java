package screens;

import game.MainGame;
import model.player.Player;
import model.puppet.PuppetPuzzle;
import model.puppet.MindSmiler;
import model.puppet.PuppetSacrifice;

import java.awt.*;
import java.awt.geom.QuadCurve2D;
import java.awt.image.BufferedImage;

final class PuppetRoomRenderer {
    private static final Font WALL_TEXT = new Font(Font.MONOSPACED, Font.BOLD, 15);
    private static final Font LABEL = new Font(Font.MONOSPACED, Font.BOLD, 13);
    private static final Color ETCHING = new Color(47, 34, 24);
    private final BufferedImage pillarFace = AssetLoader.loadImage("/floor1/tiles/wall_baseboard.png");

    private final BufferedImage wakeDoor = AssetLoader.loadImage("/floor1/tiles/wall_doorway_closed.png");

    void renderWakeDoor(Graphics2D graphics, MindSmiler mind) {
        if (!mind.doorVisible()) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            int x = mind.doorX();
            int y = mind.doorY();
            g.setColor(new Color(52, 41, 29));
            if (wakeDoor != null) g.drawImage(wakeDoor, x - 18, y - 42, 36, 46, null);
            else g.fillRect(x - 18, y - 42, 36, 46);
            g.setFont(LABEL);
            g.setColor(new Color(205, 197, 160));
            centered(g, "WAKE UP", x, y - 50);
        } finally {
            g.dispose();
        }
    }

    void renderMindEffects(Graphics2D graphics, MindSmiler mind, Player player, BufferedImage[] grain) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            var phase = mind.phase();
            boolean ambush = phase == MindSmiler.Phase.AMBUSH;
            boolean attack = phase == MindSmiler.Phase.CAUGHT || ambush && mind.elapsed() >= 0.5;
            if (ambush || phase == MindSmiler.Phase.CHASE || phase == MindSmiler.Phase.WATCHING
                    || phase == MindSmiler.Phase.ARRIVAL || attack) {
                String state = attack ? "attack" : phase == MindSmiler.Phase.CHASE ? "walk" : "idle";
                double animationTime = ambush && attack ? mind.elapsed() - 0.5 : mind.elapsed();
                drawMindSmiler(g, mind, player.getCenterX(), state, animationTime);
            }
            if (grain.length > 0 && (attack || phase == MindSmiler.Phase.REVEAL && mind.elapsed() < 0.25)) {
                int frame = (int) (mind.elapsed() * 24) % grain.length;
                g.setComposite(AlphaComposite.SrcOver.derive(0.52f));
                g.drawImage(grain[frame], 0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, null);
                g.setComposite(AlphaComposite.SrcOver);
            }
            if (phase == MindSmiler.Phase.REVEAL) {
                g.setColor(new Color(213, 199, 159));
                g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 19));
                int center = MainGame.WINDOW_WIDTH / 2;
                centered(g, "YOU NEVER LEFT.", center, MainGame.WINDOW_HEIGHT / 2 - 13);
                if (mind.elapsed() >= 0.6) {
                    centered(g, "IT WAS ALL IN YOUR HEAD.", center, MainGame.WINDOW_HEIGHT / 2 + 18);
                }
            }
        } finally {
            g.dispose();
        }
    }

    private void drawMindSmiler(Graphics2D g, MindSmiler mind, double playerX, String state, double elapsed) {
        BufferedImage[] frames = AnimationCatalog.getInstance().getFrames("mind_smiler." + state);
        if (frames == null || frames.length == 0) return;
        boolean attack = state.equals("attack");
        // Fit the existing attack frames into the two fixed 250 ms presentation windows.
        int index = attack ? Math.min(frames.length - 1, (int) (elapsed / 0.25 * frames.length))
                : (int) (elapsed / 0.13) % frames.length;
        BufferedImage frame = frames[index];
        int height = attack ? 104 : 70;
        int width = Math.round(height * (float) frame.getWidth() / frame.getHeight());
        int x = (int) mind.x() - width / 2;
        int y = (int) mind.y() + 10 - height;
        boolean left = playerX < mind.x();
        g.drawImage(frame, left ? x + width : x, y, left ? -width : width, height, null);
    }

    void renderStations(Graphics2D graphics, PuppetPuzzle puzzle) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setFont(WALL_TEXT);
            g.setColor(ETCHING);
            centered(g, "TAKE THE FIRST OF EVERYTHING YOU LOSE.", 768, 395);
            centered(g, "EYES. HANDS. LEGS. MIND.", 768, 418);
            centered(g, "BECOME NOTHING.", 768, 441);
            g.setFont(LABEL);
            for (var station : puzzle.stations()) {
                int x = station.x();
                int y = station.y();
                switch (station.kind()) {
                    case HINT -> {
                        g.setColor(new Color(189, 179, 134));
                        g.fillPolygon(new int[]{x - 12, x + 9, x + 12, x - 10},
                                new int[]{y - 9, y - 10, y + 7, y + 9}, 4);
                        g.setColor(ETCHING);
                        centered(g, PuppetSacrifice.NUMERALS.get(station.sacrifice().ordinal()), x, y + 4);
                    }
                    case ALTAR -> {
                        g.setColor(puzzle.has(station.sacrifice()) ? new Color(84, 30, 24) : ETCHING);
                        centered(g, PuppetSacrifice.NUMERALS.get(station.sacrifice().ordinal())
                                + "  " + station.sacrifice(), x, y - 30);
                        String answer = puzzle.reviewAnswer(station.sacrifice());
                        if (!answer.isEmpty()) centered(g, answer, x, y - 15);
                    }
                    case TERMINAL -> drawTerminal(g, x, y, station.real());
                }
            }
        } finally {
            g.dispose();
        }
    }

    private void drawTerminal(Graphics2D g, int x, int y, boolean real) {
        g.setColor(new Color(65, 58, 44));
        if (pillarFace == null) g.fillRect(x - 13, y - 23, 26, 35);
        else g.drawImage(pillarFace, x - 13, y - 23, 26, 35, null);
        g.fillRect(x - 14, y - 23, 28, 22);
        g.setColor(new Color(105, 98, 70));
        g.drawRect(x - 14, y - 23, 28, 22);
        g.setColor(new Color(14, 25, 17));
        g.fillRect(x - 10, y - 15, 20, 11);
        g.setColor(new Color(148, 172, 114));
        g.drawLine(x - 7, y - 10, x + 5, y - 10);
        if (real) {
            g.setColor(new Color(172, 157, 129));
            g.drawLine(x + 6, y + 6, x + 11, y + 1);
        }
    }

    void renderStrings(Graphics2D graphics, PuppetPuzzle puzzle, Player player) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setColor(new Color(12, 10, 8, 235));
            g.setStroke(new BasicStroke(1.5f));
            int released = puzzle.finale() == 0 ? 0 : (int) ((3.1 - puzzle.finale()) / 0.32);
            for (int i = released; i < puzzle.strings().size(); i++) {
                PuppetSacrifice sacrifice = puzzle.strings().get(i);
                double x = player.getCenterX();
                double y = player.getY();
                double anchorX = x + (sacrifice.ordinal() - 1.5) * 16;
                switch (sacrifice) {
                    case EYES -> y += 12;
                    case HANDS -> {
                        x += player.isFacingLeft() ? -17 : 17;
                        y += 29;
                    }
                    case LEGS -> y += player.getHeight() - 5;
                    case MIND -> y -= 8;
                }
                double sway = Math.sin(puzzle.time() * 3 + i * 1.5) * 9;
                g.draw(new QuadCurve2D.Double(anchorX, y - 260, anchorX + sway, y - 54, x, y));
            }
        } finally {
            g.dispose();
        }
    }

    void renderSequence(Graphics2D graphics, PuppetPuzzle puzzle, BufferedImage[] grain) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            int width = MainGame.WINDOW_WIDTH;
            int height = MainGame.WINDOW_HEIGHT;
            boolean dark = puzzle.finale() > 0.2 && puzzle.finale() < 1.95
                    || puzzle.ritual() > 0 && puzzle.lastSacrifice() == PuppetSacrifice.MIND;
            if (dark) {
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, width, height);
            }
            if (grain.length > 0 && puzzle.ritual() > 0 && puzzle.lastSacrifice() != PuppetSacrifice.EYES) {
                int frame = (int) (puzzle.time() * 24) % grain.length;
                g.setComposite(AlphaComposite.SrcOver.derive((float) puzzle.ritual() * 0.50f));
                g.drawImage(grain[frame], frame % 2 == 0 ? -3 : 3, 0, width, height, null);
                g.setComposite(AlphaComposite.SrcOver);
            }
            String message = puzzle.message();
            if (!message.isEmpty()) {
                g.setColor(new Color(9, 9, 7, 204));
                g.fillRect(142, 36, width - 284, 68);
                g.setColor(new Color(213, 199, 159));
                g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 17));
                if (message.startsWith("GIVE ME")) {
                    centered(g, "THE PUPPET", width / 2, 60);
                    centered(g, message, width / 2, 85);
                } else if (puzzle.finale() > 0) {
                    centered(g, "YOU GAVE ME EVERYTHING.", width / 2, 57);
                    centered(g, "NOW THERE IS NOTHING LEFT.", width / 2, 77);
                    if (puzzle.finale() < 1.85) centered(g, "VOID.", width / 2, 97);
                } else {
                    String[] lines = message.split("\n");
                    int y = 77 - (lines.length - 1) * 10;
                    for (String line : lines) {
                        centered(g, line, width / 2, y);
                        y += 20;
                    }
                }
            }
        } finally {
            g.dispose();
        }
    }

    private void centered(Graphics2D g, String text, int x, int baseline) {
        g.drawString(text, x - g.getFontMetrics().stringWidth(text) / 2, baseline);
    }
}
