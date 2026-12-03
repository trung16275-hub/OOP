package screens;

import game.MainGame;
import model.player.Player;
import model.puzzle.PasswordPuzzle;

import java.awt.*;
import java.awt.event.KeyEvent;

final class KeypadUI {
    private static final int WIDTH = 326;
    private static final int HEIGHT = 422;
    private static final int X = (MainGame.WINDOW_WIDTH - WIDTH) / 2;
    private static final int Y = (MainGame.WINDOW_HEIGHT - HEIGHT) / 2;
    private static final int CELL_W = 86;
    private static final int CELL_H = 50;
    private static final int GRID_X = X + 24;
    private static final int GRID_Y = Y + 125;
    private static final String[] BUTTONS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "CLEAR", "0", "ENTER"};
    private static final Color GREEN = new Color(163, 222, 156);

    private final StringBuilder digits = new StringBuilder(4);
    private boolean open;
    private String status = "";
    private double grantedLeft;

    void open() {
        open = true;
        digits.setLength(0);
        status = "";
        grantedLeft = 0;
    }

    void close() {
        open = false;
    }

    boolean isOpen() { return open; }

    void update(PasswordPuzzle puzzle, double delta) {
        if (puzzle.corruption().forceCloseKeypad()) close();
        if (grantedLeft > 0) {
            grantedLeft -= delta;
            if (grantedLeft <= 0) close();
        }
    }

    void keyPressed(KeyEvent event, PasswordPuzzle puzzle, Player player) {
        if (event.isAltDown()) return;
        int key = event.getKeyCode();
        if (key == KeyEvent.VK_ESCAPE) close();
        else if (key == KeyEvent.VK_BACK_SPACE) {
            if (acceptsInput(puzzle) && !digits.isEmpty()) digits.deleteCharAt(digits.length() - 1);
        } else if (key == KeyEvent.VK_ENTER) press("ENTER", puzzle, player);
        else if (key >= KeyEvent.VK_0 && key <= KeyEvent.VK_9) {
            press(Integer.toString(key - KeyEvent.VK_0), puzzle, player);
        } else if (key >= KeyEvent.VK_NUMPAD0 && key <= KeyEvent.VK_NUMPAD9) {
            press(Integer.toString(key - KeyEvent.VK_NUMPAD0), puzzle, player);
        }
    }

    void click(int x, int y, PasswordPuzzle puzzle, Player player) {
        for (int i = 0; i < BUTTONS.length; i++) {
            if (buttonBounds(i).contains(x, y)) {
                press(BUTTONS[i], puzzle, player);
                return;
            }
        }
    }

    private boolean acceptsInput(PasswordPuzzle puzzle) {
        return open && !puzzle.completed() && !puzzle.corruption().transitioning();
    }

    private void press(String action, PasswordPuzzle puzzle, Player player) {
        if (!acceptsInput(puzzle)) return;
        switch (action) {
            case "CLEAR" -> {
                digits.setLength(0);
                status = "";
            }
            case "ENTER" -> {
                switch (puzzle.submit(digits.toString(), player)) {
                    case INCOMPLETE -> status = "ENTER FOUR DIGITS";
                    case DENIED -> {
                        digits.setLength(0);
                        status = "ACCESS DENIED";
                    }
                    case GRANTED -> {
                        digits.setLength(0);
                        status = "ACCESS GRANTED";
                        grantedLeft = 1.5;
                    }
                }
            }
            default -> {
                if (digits.length() < 4) {
                    digits.append(action);
                    status = "";
                }
            }
        }
    }

    private Rectangle buttonBounds(int index) {
        return new Rectangle(GRID_X + index % 3 * (CELL_W + 9),
                GRID_Y + index / 3 * (CELL_H + 8), CELL_W, CELL_H);
    }

    void render(Graphics2D graphics, PasswordPuzzle puzzle) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setColor(new Color(0, 0, 0, 168));
            g.fillRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
            g.setColor(new Color(4, 11, 5));
            g.fillRect(X, Y, WIDTH, HEIGHT);
            g.setColor(new Color(66, 105, 65));
            g.drawRect(X, Y, WIDTH, HEIGHT);
            g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 18));
            g.setColor(GREEN);
            g.drawString("ACCESS TERMINAL", X + 24, Y + 31);

            g.setColor(new Color(15, 30, 16));
            g.fillRect(X + 24, Y + 46, 276, 38);
            g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 24));
            g.setColor(GREEN);
            for (int i = 0; i < 4; i++) {
                char digit = i < digits.length() ? digits.charAt(i) : '_';
                g.drawString(String.valueOf(digit), X + 95 + i * 38, Y + 73);
            }

            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 15));
            String message = status.isEmpty() ? puzzle.corruption().message() : status;
            g.setColor(status.equals("ACCESS DENIED") ? new Color(226, 139, 117) : GREEN);
            g.drawString(message, X + 24, Y + 108);
            if (puzzle.corruption().glitching()) {
                int shift = (int) (Math.sin(puzzle.time() * 100) * 10);
                g.clipRect(X + 12, Y + 92, WIDTH - 24, 12);
                g.drawString(message, X + 24 + shift, Y + 105);
                g.setClip(graphics.getClip());
            }

            for (int i = 0; i < BUTTONS.length; i++) {
                Rectangle button = buttonBounds(i);
                String label = BUTTONS[i];
                g.setColor(new Color(16, 33, 18));
                g.fill(button);
                g.setColor(new Color(65, 103, 65));
                g.draw(button);
                g.setColor(GREEN);
                g.setFont(new Font(Font.MONOSPACED, Font.BOLD, label.length() == 1 ? 19 : 15));
                drawCentered(g, label, button, button.y + (label.length() == 1 ? 22 : 30));
                if (label.length() == 1) {
                    g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
                    drawCentered(g, PasswordPuzzle.PHONE_LETTERS.get(label.charAt(0) - '0'), button, button.y + 40);
                }
            }
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
            g.setColor(new Color(117, 162, 112));
            if (puzzle.warning()) {
                g.setColor(new Color(255, 200, 122));
                g.drawString("BLACKOUT SOON   ESC  Find light", X + 24, Y + HEIGHT - 23);
            } else {
                g.drawString("ESC  Close", X + 24, Y + HEIGHT - 23);
            }
        } finally {
            g.dispose();
        }
    }

    private void drawCentered(Graphics2D g, String text, Rectangle bounds, int y) {
        g.drawString(text, bounds.x + (bounds.width - g.getFontMetrics().stringWidth(text)) / 2, y);
    }
}
