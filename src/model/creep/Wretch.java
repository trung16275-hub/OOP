
package model.creep;

import map.Room;
import model.Combatant;
import model.player.Player;

public class Wretch extends Creep {

    private static final int MAX_HP = 120;
    private static final int BASE_SPEED = 2;
    private static final int DAMAGE = 10;

    private static final double DETECTION_RANGE = 300.0;
    private static final double HITBOX_RADIUS = 30.0;

    private static final long BASE_ATTACK_COOLDOWN = 1_500_000_000L;
    private static final long ENRAGED_ATTACK_COOLDOWN = 1_200_000_000L;

    private static final long ATTACK_ANIMATION_DURATION = 350L;

    private boolean enraged;
    private boolean moving;

    private long nextAttackTime;
    private long attackAnimationEndTime;

    public Wretch() {
        super("Wretch", MAX_HP, BASE_SPEED, DAMAGE,
                DETECTION_RANGE, HITBOX_RADIUS);

        setWidth(60);
        setHeight(60);
    }

    public boolean isEnraged() {
        return enraged;
    }

    private void updateEnrageState() {
        if (!enraged && getHp() <= getMaxHp() / 2) {
            enraged = true;
        }
    }

    // Giáº£m sÃ¡t thÆ°Æ¡ng nháº­n vÃ o theo lÆ°á»£ng HP hiá»‡n táº¡i.
    @Override
    public void takeDamage(int damage) {
        if (damage <= 0 || isDead()) {
            return;
        }

        double hpPercent = getHp() * 100.0 / getMaxHp();

        int reductionPercent;

        if (hpPercent > 75) {
            reductionPercent = 0;
        } else if (hpPercent > 50) {
            reductionPercent = 10;
        } else if (hpPercent > 25) {
            reductionPercent = 20;
        } else {
            reductionPercent = 30;
        }

        int reducedDamage =
                damage * (100 - reductionPercent) / 100;

        // Äáº£m báº£o sÃ¡t thÆ°Æ¡ng dÆ°Æ¡ng khÃ´ng bá»‹ triá»‡t tiÃªu hoÃ n toÃ n.
        reducedDamage = Math.max(1, reducedDamage);

        super.takeDamage(reducedDamage);

        updateEnrageState();

    }

    // TÄƒng tá»‘c Ä‘á»™ di chuyá»ƒn tá»« 2 lÃªn 3 khi cuá»“ng ná»™.
    @Override
    public void move(double dx, double dy, Room room) {
        if (enraged) {
            super.move(dx * 1.5, dy * 1.5, room);
        } else {
            super.move(dx, dy, room);
        }
    }

    @Override
    public void updateBehavior(Player player, Room room) {
        if (player == null || player.isDead() || isDead() || isStaggered()) {
            moving = false;
            return;
        }

        updateEnrageState();
        moving = false;

        if (!canDetect(player)) {
            return;
        }

        faceToward(player);

        // Player náº±m trong vÃ¹ng táº¥n cÃ´ng.
        if (player.intersectsHurtBox(this)) {
            tryWretchAttack(player);
            return;
        }

        // Äuá»•i theo Player.
        double oldX = getX();
        double oldY = getY();

        chase(player, room);

        moving = Math.abs(getX() - oldX) > 0.01
                || Math.abs(getY() - oldY) > 0.01;
    }

    private void tryWretchAttack(Player player) {
        long now = System.nanoTime();

        if (now < nextAttackTime) {
            return;
        }

        attack(player);

        long cooldown = enraged
                ? ENRAGED_ATTACK_COOLDOWN
                : BASE_ATTACK_COOLDOWN;

        nextAttackTime = now + cooldown;

        attackAnimationEndTime =
                System.currentTimeMillis()
                        + ATTACK_ANIMATION_DURATION;
    }

    @Override
    public void attack(Combatant target) {
        if (target == null || target.isDead()) {
            return;
        }

        target.takeDamage(getBaseDamage());
    }

    // Animation
    @Override
    public String getSpriteKey() {
        return "wretch";
    }

    @Override
    public String getAnimState() {
        long now = System.currentTimeMillis();

        if (isStaggered()) {
            return "hurt";
        }

        if (now < attackAnimationEndTime) {
            return "attack";
        }

        if (moving) {
            return "walk";
        }

        return "idle";
    }

    @Override
    public int getAnimFrameDurationMs(String state) {
        switch (state) {
            case "idle":
                return 180;
            case "walk":
                return 100;
            case "attack":
                return 90;
            case "hurt":
                return 100;
            default:
                return 100;
        }
    }
}
