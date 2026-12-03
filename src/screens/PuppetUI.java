package screens;

import game.MainGame;
import model.player.Player;
import model.puppet.PuppetPuzzle;
import model.puppet.PuppetSacrifice;

import java.awt.*;
import java.awt.event.KeyEvent;

final class PuppetUI {
    private static final Color INK = new Color(189, 203, 160);
    private static final Color WARNING = new Color(217, 148, 120);
    private static final int X = 227;
    private static final int Y = 116;
    private static final int WIDTH = 570;
    private static final int HEIGHT = 344;
    private PuppetPuzzle.Station station;
    private Integer confirmation;
    private final StringBuilder letters = new StringBuilder(4);
    private String status = "";
    private double statusLeft;
    private double decoyLeft;
    private double protectionLeft;

    boolean isOpen() { return station != null; }

    void open(PuppetPuzzle.Station target) {
        station = target;
        confirmation = null;
        letters.setLength(0);
        status = "";
        statusLeft = 0;
        decoyLeft = 0;
        protectionLeft = 18;
    }

    void reset() { station = null; }

    private void close(PuppetPuzzle puzzle) {
        reset();
        puzzle.overlayClosed();
    }

    void update(PuppetPuzzle puzzle, double delta) {
        if (!isOpen()) return;
        statusLeft -= delta;
        if (decoyLeft > 0) {
            decoyLeft -= delta;
            if (decoyLeft <= 0) {
                puzzle.removeDecoy(station);
                close(puzzle);
            }
        } else if (puzzle.hasLiveFacelings()) {
            protectionLeft -= delta;
            if (protectionLeft <= 0) close(puzzle);
        }
    }

    void keyPressed(KeyEvent event, PuppetPuzzle puzzle, Player player) {
        if (event.isAltDown() || decoyLeft > 0) return;
        int key = event.getKeyCode();
        if (key == KeyEvent.VK_ESCAPE) {
            if (confirmation != null) confirmation = null;
            else close(puzzle);
            return;
        }
        if (station.sacrifice() != null && puzzle.hasResult(station.sacrifice())) {
            if (key == KeyEvent.VK_ENTER) close(puzzle);
            return;
        }
        switch (station.kind()) {
            case HINT -> { if (key == KeyEvent.VK_ENTER) close(puzzle); }
            case ALTAR -> answer(key, puzzle, player);
            case TERMINAL -> type(event, puzzle, player);
        }
    }

    private void answer(int key, PuppetPuzzle puzzle, Player player) {
        if (confirmation != null) {
            if (key == KeyEvent.VK_ENTER) {
                if (puzzle.accept(station, confirmation, player)) {
                    // The ritual itself protects the player and then resumes the chase.
                    reset();
                }
            }
            return;
        }
        int choice;
        if (key >= KeyEvent.VK_A && key <= KeyEvent.VK_D) choice = key - KeyEvent.VK_A;
        else if (key >= KeyEvent.VK_NUMPAD1 && key <= KeyEvent.VK_NUMPAD4) choice = key - KeyEvent.VK_NUMPAD1;
        else choice = key - KeyEvent.VK_1;
        if (choice < 0 || choice >= 4) return;
        if (station.sacrifice().matches(choice)) {
            confirmation = choice;
            statusLeft = 0;
        } else {
            status = "INCORRECT.";
            statusLeft = 1.2;
        }
    }

    private void type(KeyEvent event, PuppetPuzzle puzzle, Player player) {
        int key = event.getKeyCode();
        if (key == KeyEvent.VK_ENTER) {
            switch (puzzle.submit(station, letters.toString(), player)) {
                case INCOMPLETE -> status = "ENTER FOUR LETTERS.";
                case MISSING_SACRIFICES -> status = "SOMETHING IS STILL YOURS.";
                case DENIED -> {
                    status = "ACCESS DENIED.";
                    letters.setLength(0);
                }
                case DECOY -> decoyLeft = 1.8;
                case GRANTED -> {
                    reset();
                    return;
                }
            }
            statusLeft = 1.6;
        } else if (key == KeyEvent.VK_BACK_SPACE && !letters.isEmpty()) {
            letters.deleteCharAt(letters.length() - 1);
        } else {
            char letter = Character.toUpperCase(event.getKeyChar());
            if (letter >= 'A' && letter <= 'Z' && letters.length() < 4) {
                letters.append(letter);
                statusLeft = 0;
            }
        }
    }

    void render(Graphics2D graphics, PuppetPuzzle puzzle) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setColor(new Color(0, 0, 0, 167));
            g.fillRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
            g.setColor(new Color(12, 16, 12));
            g.fillRect(X, Y, WIDTH, HEIGHT);
            g.setColor(INK);
            g.drawRect(X, Y, WIDTH, HEIGHT);
            g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 21));
            PuppetSacrifice sacrifice = station.sacrifice();
            String title = station.kind() == PuppetPuzzle.Kind.TERMINAL ? "ACCESS TERMINAL"
                    : PuppetSacrifice.NUMERALS.get(sacrifice.ordinal()) + " / " + sacrifice;
            g.drawString(title, X + 25, Y + 39);
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 16));
            String controls = "ESC  Close";
            if (confirmation != null) {
                g.drawString("CORRECT", X + 25, Y + 79);
                g.drawString("SACRIFICE YOUR " + sacrifice + "?", X + 25, Y + 104);
                g.setColor(WARNING);
                g.drawString("THIS DECISION CANNOT BE UNDONE.", X + 25, Y + 147);
                controls = "ENTER  Accept        ESC  Cancel";
            } else if (station.kind() == PuppetPuzzle.Kind.TERMINAL) {
                g.drawString(String.format("%-4s", letters).replace(' ', '_'), X + 25, Y + 104);
                if (station.real() && puzzle.stage() < 4) {
                    g.drawString("SACRIFICES " + puzzle.stage() + "/4", X + 25, Y + 150);
                    if (statusLeft <= 0) g.drawString("SOMETHING IS STILL YOURS.", X + 25, Y + 188);
                }
                if (decoyLeft > 0) {
                    g.setColor(decoyLeft > 0.8 ? INK : WARNING);
                    g.drawString(decoyLeft > 0.8 ? "CORRECT PASSWORD." : "WRONG REALITY.", X + 25, Y + 222);
                }
                controls = "ENTER  Submit        BACKSPACE  Erase        ESC  Close";
            } else if (puzzle.hasResult(sacrifice)) {
                g.drawString(sacrifice + ": " + puzzle.reviewAnswer(sacrifice), X + 25, Y + 104);
            } else {
                int y = drawWrapped(g, sacrifice.question(), X + 25, Y + 85);
                if (station.kind() == PuppetPuzzle.Kind.HINT) {
                    String hint = switch (sacrifice) {
                        case EYES -> "The dark takes only what lets you see.";
                        case HANDS -> "A puppet follows the will behind the strings.";
                        case LEGS -> "What did the broken bones take away?";
                        case MIND -> "What would waking normally bring to an end?";
                    };
                    drawWrapped(g, hint, X + 25, y + 22);
                } else {
                    for (int i = 0; i < 4; i++) {
                        g.drawString((char) ('A' + i) + ". " + sacrifice.options().get(i), X + 25, y + 14 + i * 26);
                    }
                    controls = "A-D / 1-4  Choose        ESC  Close";
                }
            }
            if (statusLeft > 0 && decoyLeft <= 0) {
                g.setColor(WARNING);
                g.drawString(status, X + 25, Y + HEIGHT - 63);
            }
            g.setColor(INK);
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
            g.drawString(controls, X + 25, Y + HEIGHT - 31);
            if (puzzle.hasLiveFacelings() && decoyLeft == 0) {
                g.drawString((int) Math.ceil(protectionLeft) + "s", X + WIDTH - 55, Y + 32);
            }
        } finally {
            g.dispose();
        }
    }

    private int drawWrapped(Graphics2D g, String text, int x, int y) {
        String line = "";
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (g.getFontMetrics().stringWidth(next) > WIDTH - 50) {
                g.drawString(line, x, y);
                y += 23;
                line = word;
            } else line = next;
        }
        g.drawString(line, x, y);
        return y + 23;
    }
}
