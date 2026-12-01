package test;

import java.awt.Rectangle;
import java.util.function.Consumer;
import map.Room;
import model.Enemy;
import model.Projectile;
import model.boss.Boss1;
import model.player.Player;
import model.weapon.Bat;
import model.weapon.Weapon;

/** Behavioral checks for weapon-owned attacks and the player's remaining collision areas. */
public final class BatHitboxTest {
    private static final Consumer<Projectile> NO_PROJECTILES = projectile -> {
        throw new AssertionError("Bat must not create projectiles");
    };

    private static final class Target extends Enemy {
        private int damageEvents;

        Target(double centerX, double centerY) {
            super("Target", 100, 0, 5, 0, 8);
            setWidth(16);
            setHeight(16);
            setX(centerX - 8);
            setY(centerY - 8);
        }

        @Override
        public void takeDamage(int damage) {
            if (damage > 0 && !isDead()) {
                damageEvents++;
            }
            super.takeDamage(damage);
        }
    }

    public static void main(String[] args) {
        testDirectionalAttack();
        testMirroredAttack();
        testMultipleTargetsAndCircleCorner();
        testWeaponOwnsDamage();
        testCooldown();
        testInvalidAttackers();
        testPlayerHasNoCircularHitbox();
        testPlayerStillReceivesDamage();
        testPlayerStillCollidesWithWalls();
        testBossAttackUsesPlayerHurtBox();
        System.out.println("PASS: Bat hitbox, directions, damage, cooldown, and player collision regressions.");
    }

    private static Player player() {
        Player player = new Player();
        player.setX(200);
        player.setY(200);
        player.equip(new Bat());
        return player;
    }

    private static void testDirectionalAttack() {
        Player player = player();
        Bat bat = (Bat) player.getCurrentWeapon();
        Rectangle body = player.getHurtBounds();
        Target front = new Target(body.getMaxX() + 20, body.getCenterY());
        Target rear = new Target(body.getMinX() - 20, body.getCenterY());
        Target far = new Target(body.getMaxX() + 80, body.getCenterY());
        Target above = new Target(body.getMaxX() + 20, body.getMinY() - 25);
        Target below = new Target(body.getMaxX() + 20, body.getMaxY() + 25);
        Room room = new Room();
        room.getEnemies().addAll(java.util.List.of(front, rear, far, above, below));
        check(bat.tryAttack(player, room, NO_PROJECTILES), "A valid swing should start");
        check(front.getHp() == 100 - bat.getDamage(), "Front target must take Bat damage");
        for (Target missed : java.util.List.of(rear, far, above, below)) {
            check(missed.getHp() == 100, "Targets behind or outside the swing must be missed");
        }
    }

    private static void testMirroredAttack() {
        Player player = player();
        player.setFacingLeft(true);
        Bat bat = (Bat) player.getCurrentWeapon();
        Rectangle body = player.getHurtBounds();
        Target front = new Target(body.getMinX() - 20, body.getCenterY());
        Target rear = new Target(body.getMaxX() + 20, body.getCenterY());
        Room room = new Room();
        room.addEnemy(front);
        room.addEnemy(rear);
        bat.tryAttack(player, room, NO_PROJECTILES);
        check(front.getHp() == 100 - bat.getDamage(), "Left-facing Bat must hit to the left");
        check(rear.getHp() == 100, "Left-facing Bat must miss the right side");
    }

    private static void testMultipleTargetsAndCircleCorner() {
        Player player = player();
        Bat bat = (Bat) player.getCurrentWeapon();
        Rectangle body = player.getHurtBounds();
        Rectangle swing = bat.getHitbox(player);
        Target upper = new Target(body.getMaxX() + 20, body.getCenterY() - 10);
        Target lower = new Target(body.getMaxX() + 20, body.getCenterY() + 10);
        // The target's bounding rectangle overlaps this corner, but its radius-8 circle does not.
        Target corner = new Target(swing.getMaxX() + 7, swing.getMaxY() + 7);
        Room room = new Room();
        room.addEnemy(upper);
        room.addEnemy(lower);
        room.addEnemy(corner);
        room.addEnemy(null);
        bat.tryAttack(player, room, NO_PROJECTILES);
        check(upper.damageEvents == 1 && lower.damageEvents == 1, "Each struck enemy must be damaged once");
        check(corner.damageEvents == 0, "Rectangle corner must not falsely hit the enemy circle");
    }

    private static void testWeaponOwnsDamage() {
        Player player = player();
        Bat bat = new Bat();
        player.equip(new Weapon("Other weapon", 99));
        Rectangle body = player.getHurtBounds();
        Target target = new Target(body.getMaxX() + 20, body.getCenterY());
        Room room = new Room();
        room.addEnemy(target);
        bat.tryAttack(player, room, NO_PROJECTILES);
        check(target.getHp() == 100 - bat.getDamage(), "Bat must apply its own damage value");
    }

    private static void testCooldown() {
        Player player = player();
        Bat bat = (Bat) player.getCurrentWeapon();
        Rectangle body = player.getHurtBounds();
        Target target = new Target(body.getMaxX() + 20, body.getCenterY());
        Room room = new Room();
        room.addEnemy(target);
        player.requestWeaponAttack();
        player.updateAction(room, NO_PROJECTILES);
        player.requestWeaponAttack();
        player.updateAction(room, NO_PROJECTILES);
        check(target.getHp() == 100 - bat.getDamage(), "Cooldown must reject an immediate second swing");
        check(target.damageEvents == 1, "One accepted swing must damage each target once");
    }

    private static void testInvalidAttackers() {
        Bat bat = new Bat();
        Room room = new Room();
        check(!bat.tryAttack(null, room, NO_PROJECTILES), "Null player must not swing");
        Player player = player();
        check(!bat.tryAttack(player, null, NO_PROJECTILES), "Null room must not swing");
        player.takeDirectDamage(player.getMaxHp());
        check(!bat.tryAttack(player, room, NO_PROJECTILES), "Dead player must not swing");
    }

    private static void testPlayerHasNoCircularHitbox() {
        for (java.lang.reflect.Method method : Player.class.getMethods()) {
            check(!method.getName().equals("getHitboxRadius"), "Player must not inherit a circular attack hitbox");
        }
    }

    private static void testPlayerStillReceivesDamage() {
        Player player = player();
        Rectangle body = player.getHurtBounds();
        Target enemy = new Target(body.getCenterX(), body.getCenterY());
        int before = player.getHp() + player.getArmor();
        enemy.tryContactAttack(player);
        check(player.getHp() + player.getArmor() == before - enemy.getBaseDamage(),
                "Player HurtBox must still receive enemy contact damage");
        Projectile projectile = new Projectile(body.getCenterX(), body.getCenterY(), 1, 0, 1, 7);
        check(projectile.hits(player), "Projectile must still detect the player");
        before = player.getHp() + player.getArmor();
        projectile.hitPlayer(player);
        check(player.getHp() + player.getArmor() == before - 7, "Projectile damage must still reach the player");
    }

    private static void testPlayerStillCollidesWithWalls() {
        Player player = player();
        Room room = new Room();
        player.setX(50); // Movement bounds start at x=64, against the room's left wall.
        double before = player.getX();
        player.move(-1, 0, room);
        check(player.getX() == before, "Player movement bounds must still block the room wall");
        player.move(1, 0, room);
        check(player.getX() > before, "Player must still move into open floor");
    }

    private static void testBossAttackUsesPlayerHurtBox() {
        Player player = player();
        Rectangle body = player.getHurtBounds();
        Boss1 boss = new Boss1(10);
        boss.setX(body.getMaxX() + 8 - boss.getWidth() / 2.0);
        boss.setY(body.getCenterY() - boss.getHeight() / 2.0);
        check(boss.isWithinHitbox(player), "Boss attack must overlap the player's HurtBox");
        boss.setX(body.getMaxX() + 14 - boss.getWidth() / 2.0);
        check(!boss.isWithinHitbox(player), "Separated boss attack must miss the player");
        boss.setX(body.getMaxX() + 8 - boss.getWidth() / 2.0);
        boss.setY(body.getMaxY() + 8 - boss.getHeight() / 2.0);
        check(!boss.isWithinHitbox(player), "Boss circle must not hit beyond a HurtBox corner");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
