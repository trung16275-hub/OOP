package test;

import java.util.List;
import map.Room;
import model.creep.Duck;
import model.player.Player;

public class MovementCollisionTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    private static Duck duck(double x, double y) {
        Duck duck = new Duck();
        duck.setX(x);
        duck.setY(y);
        return duck;
    }
    public static void main(String[] args) {
        Room room = new Room();
        Player player = new Player();
        player.setX(300);
        player.setY(300);
        room.setPlayer(player);
        Duck enemy = duck(390, 307);
        room.addEnemy(enemy);
        for (int i = 0; i < 60; i++) enemy.updateBehavior(player, room);
        check(!enemy.getMovementBounds().intersects(player.getMovementBounds()), "Enemy passed through Player");
        check(enemy.isWithinHitbox(player), "Blocking must still allow melee contact");
        for (int i = 0; i < 60; i++) player.move(1, 0, room);
        check(!enemy.getMovementBounds().intersects(player.getMovementBounds()), "Player passed through Enemy");
        player.takeDamage(1, -1, 0);
        player.applyKnockback(room);
        check(!enemy.getMovementBounds().intersects(player.getMovementBounds()), "Knockback passed through Enemy");
        Duck second = duck(enemy.getX(), enemy.getY());
        room.addEnemy(second);
        room.resolveCombatantOverlaps();
        check(!enemy.getMovementBounds().intersects(second.getMovementBounds()), "Existing overlap unresolved");
        for (int i = 0; i < 100; i++) second.move(-1, 0, room);
        check(!enemy.getMovementBounds().intersects(second.getMovementBounds()), "Enemies passed through each other");
        enemy.takeDamage(100);
        List<Duck> clones = enemy.createSplitClones(room);
        check(clones.size() == 2, "Expected two split Ducks");
        check(!clones.get(0).getMovementBounds().intersects(clones.get(1).getMovementBounds()), "Split Ducks overlap");
        for (Duck clone : clones) {
            check(!room.checkCollision(clone.getMovementBounds()), "Split Duck inside wall");
            check(!room.checkCombatantCollision(clone, clone.getMovementBounds()), "Split Duck inside another entity");
        }
        Duck runner = duck(600, 300);
        room.addEnemy(runner);
        Duck obstacle = duck(500, 300);
        room.addEnemy(obstacle);
        runner.move(-100, 0, room);
        check(runner.getX() > obstacle.getX(), "Fast movement tunneled through Enemy");
        check(!runner.getMovementBounds().intersects(obstacle.getMovementBounds()), "Fast movement overlaps Enemy");
        System.out.println("PASS: player/enemy blocking, melee reach, knockback, overlap resolution, splitting and fast movement.");
    }
}