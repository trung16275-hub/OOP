package test;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Supplier;
import map.Room;
import model.Enemy;
import model.boss.Boss1;
import model.boss.Boss4;
import model.boss.boss2.Boss2;
import model.boss.boss2.Boss2Minion;
import model.creep.AttackCreep;
import model.creep.Duck;
import model.creep.Stalker;
import model.creep.Wretch;
import model.player.Player;
import model.weapon.Ak47;

/** Ordinary monster attacks must use the same circle shown by the debug renderer. */
public final class EnemyHitboxTest {
    private static final List<Supplier<Enemy>> MONSTERS = List.of(
            Duck::new, AttackCreep::new, Wretch::new, Stalker::new,
            () -> new Boss2Minion(0, 0), Boss1::new, Boss2::new, Boss4::new);

    private static final class ContactEnemy extends Enemy {
        ContactEnemy() {
            super("Contact test", 100, 0, 5, 300, 8);
            setWidth(40);
            setHeight(40);
        }
    }

    public static void main(String[] args) throws Exception {
        testOrdinaryAttackGeometry();
        testInvalidTargetsAndDeadAttackers();
        testContactUsesCircleAndPreservesCooldown();
        testDuckRechecksAtDamageTime();
        testDuckHitsOncePerSwing();
        testCreepsKeepChasingUntilContact();
        testStalkerStunRequiresContact();
        testSpecialExplosionRetainsItsRange();
        System.out.println("PASS: ordinary enemy hitboxes, HurtBox contact, Duck timing, chase, stun, and special-skill exception.");
    }

    private static Player player() {
        Player player = new Player();
        player.setX(300);
        player.setY(300);
        return player;
    }

    private static int health(Player player) {
        return player.getHp() + player.getArmor();
    }

    private static void center(Enemy enemy, double x, double y) {
        enemy.setX(x - enemy.getWidth() / 2.0);
        enemy.setY(y - enemy.getHeight() / 2.0);
    }

    private static void testOrdinaryAttackGeometry() {
        for (Supplier<Enemy> factory : MONSTERS) {
            Player player = player();
            Rectangle hurt = player.getHurtBounds();
            Enemy enemy = factory.get();
            double radius = enemy.getHitboxRadius();

            center(enemy, hurt.getMaxX() + radius + 2, hurt.getCenterY());
            int before = health(player);
            enemy.attack(player);
            check(health(player) == before, enemy.getName() + " attacked outside its circle");

            center(enemy, hurt.getMaxX() + radius * 0.75, hurt.getMaxY() + radius * 0.75);
            enemy.attack(player);
            check(health(player) == before, enemy.getName() + " falsely hit a HurtBox corner");

            center(enemy, hurt.getMaxX() + radius, hurt.getCenterY());
            enemy.attack(player);
            check(health(player) == before - enemy.getBaseDamage(),
                    enemy.getName() + " must hit when its circle touches HurtBox");

            player = player();
            hurt = player.getHurtBounds();
            center(enemy, hurt.getMaxX() + radius - 1, hurt.getCenterY());
            before = health(player);
            enemy.attack(player);
            check(health(player) == before - enemy.getBaseDamage(),
                    enemy.getName() + " must hit an overlapping HurtBox");

            player = player();
            player.setFacingLeft(true);
            hurt = player.getHurtBounds();
            center(enemy, hurt.getMinX() - radius + 1, hurt.getCenterY());
            before = health(player);
            enemy.attack(player);
            check(health(player) == before - enemy.getBaseDamage(),
                    enemy.getName() + " must use mirrored Player HurtBox");
        }
    }

    private static void testInvalidTargetsAndDeadAttackers() {
        for (Supplier<Enemy> factory : MONSTERS) {
            Enemy enemy = factory.get();
            enemy.attack(null);
            Player deadPlayer = player();
            deadPlayer.takeDirectDamage(deadPlayer.getMaxHp());
            center(enemy, deadPlayer.getHurtBounds().getCenterX(), deadPlayer.getHurtBounds().getCenterY());
            int deadHealth = health(deadPlayer);
            enemy.attack(deadPlayer);
            check(health(deadPlayer) == deadHealth, "Dead Player must not receive another normal hit");

            Player player = player();
            center(enemy, player.getHurtBounds().getCenterX(), player.getHurtBounds().getCenterY());
            enemy.takeDamage(enemy.getMaxHp());
            check(enemy.isDead(), "Test monster must be dead");
            int before = health(player);
            enemy.attack(player);
            check(health(player) == before, "Dead " + enemy.getName() + " must not attack");
        }
    }

    private static void testContactUsesCircleAndPreservesCooldown() {
        Player player = player();
        Rectangle hurt = player.getHurtBounds();
        ContactEnemy enemy = new ContactEnemy();
        center(enemy, hurt.getMaxX() + 7, hurt.getMaxY() + 7);
        Rectangle sprite = new Rectangle((int) enemy.getX(), (int) enemy.getY(),
                enemy.getWidth(), enemy.getHeight());
        check(sprite.intersects(hurt), "Contact fixture must overlap the sprite rectangle");
        int before = health(player);
        enemy.tryContactAttack(player);
        check(health(player) == before, "Sprite rectangle alone must not cause contact damage");

        center(enemy, hurt.getMaxX() + 7, hurt.getCenterY());
        enemy.tryContactAttack(player);
        check(health(player) == before - enemy.getBaseDamage(), "A miss must not consume contact cooldown");
        enemy.tryContactAttack(player);
        check(health(player) == before - enemy.getBaseDamage(), "Contact cooldown must still prevent repeated hits");
    }

    private static Duck attackingDuck(Player player, Room room) {
        Rectangle hurt = player.getHurtBounds();
        Duck duck = new Duck();
        center(duck, hurt.getMaxX() + duck.getHitboxRadius() - 1, hurt.getCenterY());
        room.addEnemy(duck);
        duck.updateBehavior(player, room);
        check(duck.getAnimState().equals("attack"), "Touching Duck must start its attack animation");
        return duck;
    }

    private static void testDuckRechecksAtDamageTime() throws Exception {
        Player player = player();
        Room room = new Room();
        Duck duck = attackingDuck(player, room);
        longField(Duck.class, duck, "attackStartTime", System.nanoTime() - 250_000_000L);
        int before = health(player);
        double originalX = player.getX();
        // Escape the body hitbox while remaining within the former 66 px damage range.
        player.setX(originalX - 40);
        check(!duck.isWithinHitbox(player) && duck.distanceTo(player) < 66,
                "Escape fixture must expose the former distance-only damage bug");
        duck.updateBehavior(player, room);
        check(health(player) == before, "Leaving the Duck hitbox during windup must avoid damage");
        player.setX(originalX);
        duck.updateBehavior(player, room);
        check(health(player) == before, "Returning after the strike must not create a late hit");
    }

    private static void testDuckHitsOncePerSwing() throws Exception {
        Player player = player();
        Room room = new Room();
        Duck duck = attackingDuck(player, room);
        int before = health(player);
        longField(Duck.class, duck, "attackStartTime", System.nanoTime() - 250_000_000L);
        duck.updateBehavior(player, room);
        duck.updateBehavior(player, room);
        check(health(player) == before - duck.getBaseDamage(), "Duck must deal damage only once per swing");
    }

    private static void testCreepsKeepChasingUntilContact() {
        for (Supplier<Enemy> factory : MONSTERS.subList(0, 4)) {
            Player player = player();
            player.equip(new Ak47()); // Stalker detects this weapon without taking stagger damage.
            Rectangle hurt = player.getHurtBounds();
            Enemy enemy = factory.get();
            center(enemy, hurt.getMaxX() + enemy.getHitboxRadius() + 2, hurt.getCenterY());
            double oldX = enemy.getX();
            int before = health(player);
            enemy.updateBehavior(player, new Room());
            check(enemy.getX() < oldX, enemy.getName() + " stopped at its obsolete center-distance range");
            check(health(player) == before, "Chasing before contact must not cause damage");
        }
    }

    private static void testStalkerStunRequiresContact() {
        Player player = player();
        Rectangle hurt = player.getHurtBounds();
        Stalker stalker = new Stalker();
        center(stalker, hurt.getMaxX() + stalker.getHitboxRadius() + 1, hurt.getCenterY());
        stalker.attack(player);
        check(!player.isMovementLocked(), "Missed Stalker attack must not stun Player");
        center(stalker, hurt.getMaxX() + stalker.getHitboxRadius() - 1, hurt.getCenterY());
        stalker.attack(player);
        check(player.isMovementLocked(), "Successful Stalker attack must retain its stun");
    }

    private static void testSpecialExplosionRetainsItsRange() throws Exception {
        Player player = player();
        Boss2 boss = new Boss2();
        center(boss, player.getCenterX() + 80, player.getCenterY());
        check(!boss.isWithinHitbox(player), "Explosion fixture must be outside the boss's body hitbox");
        longField(Boss2.class, boss, "lastExplosion", System.nanoTime() - 6_000_000_000L);
        int before = health(player);
        boss.updateBehavior(player, new Room());
        check(boss.isExploding() && health(player) < before,
                "Special explosion must still damage within its own area outside ordinary body contact");
    }

    private static void longField(Class<?> owner, Object instance, String name, long value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.setLong(instance, value);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
