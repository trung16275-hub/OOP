package model.creep;

import map.Room;
import model.player.Player;
import model.puppet.PuppetPuzzle;

public final class PuppetFaceling extends Creep {
    private final int role;
    private final PuppetPuzzle puzzle;
    private double nextAttack;
    private boolean moving;
    private long deathTime;

    public PuppetFaceling(int role, PuppetPuzzle puzzle) {
        super("Faceling", 20, 2, 6, 1800, 22);
        this.role = role;
        this.puzzle = puzzle;
        setWidth(48);
        setHeight(56);
    }

    @Override
    public void updateBehavior(Player player, Room room) {
        moving = false;
        if (isDead() || isStaggered() || !puzzle.facelingsAwake()) return;
        faceToward(player);
        if (!puzzle.canPursue(role)) return;
        if (isWithinHitbox(player)) {
            if (puzzle.time() >= nextAttack && dealNormalAttackDamage(player)) {
                nextAttack = puzzle.time() + 1.4;
            }
            return;
        }
        double px = player.getCenterX() - getCenterX();
        double py = player.getCenterY() - getCenterY();
        double flank = Math.min(55, Math.max(0, Math.hypot(px, py) - 55) * 0.5);
        double dx = px;
        double dy = py;
        switch (role) {
            case 1 -> dx -= flank;
            case 2 -> dx += flank;
            case 3 -> {
                dx += puzzle.headingX() * flank;
                dy += puzzle.headingY() * flank;
            }
            default -> { }
        }
        double distance = Math.hypot(dx, dy);
        if (distance < 1) return;
        double oldX = getX();
        double oldY = getY();
        double rate = player.getSpeed() * 0.44 / getSpeed();
        move(dx / distance * rate, dy / distance * rate, room);
        if (oldX == getX() && oldY == getY()) {
            double side = role % 2 == 0 ? 1 : -1;
            move(-dy / distance * rate * side, dx / distance * rate * side, room);
        }
        moving = oldX != getX() || oldY != getY();
    }

    @Override
    public void takeDamage(int damage) {
        if (isDead()) return;
        super.takeDamage(damage);
        if (isDead()) deathTime = System.nanoTime();
    }

    @Override
    public String getSpriteKey() { return "faceling"; }

    @Override
    public String getAnimState() {
        if (isDead()) return "death";
        if (!puzzle.facelingsAwake()) return "idle";
        if (isStaggered()) return "hurt";
        if (puzzle.time() < nextAttack - 1.05) return "attack";
        return moving ? "walk" : "idle";
    }

    @Override
    public int resolveAnimFrameIndex(String state, int count) {
        return isDead() ? Math.min(count - 1, (int) ((System.nanoTime() - deathTime) / 140_000_000))
                : super.resolveAnimFrameIndex(state, count);
    }

    @Override
    public boolean isRemovable() {
        return isDead() && System.nanoTime() - deathTime >= 560_000_000;
    }

    public int role() { return role; }
}
