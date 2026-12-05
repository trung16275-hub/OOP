
package model.creep;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.Combatant;
import model.Enemy;
import model.player.Player;

public class Wretch extends Enemy {

    private static final int MAX_HP = 120;
    private static final int BASE_SPEED = 2;
    private static final int DAMAGE = 10;

    private static final double DETECTION_RANGE = Double.POSITIVE_INFINITY;
    private static final double HITBOX_RADIUS = 30.0;

    private static final long BASE_ATTACK_COOLDOWN = 1_500_000_000L;
    private static final long ENRAGED_ATTACK_COOLDOWN = 1_200_000_000L;

    private static final long ATTACK_ANIMATION_DURATION = 350L;
    private static final long HURT_ANIMATION_DURATION = 250L;
    private static final int DEATH_FRAME_COUNT = 4;
    private static final int DEATH_FRAME_DURATION_MS = 120;

    private boolean enraged;
    private boolean moving;
    private boolean hasAttacked;
    private boolean deathStarted;

    private long lastAttackTime;
    private long attackAnimationEndTime;
    private long hurtAnimationEndTime;
    private long deathAnimationStartMs;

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
            SoundService.play(SoundId.ENEMY_WRETCH_ENRAGE);
        }
    }

    // Giảm sát thương nhận vào theo lượng HP hiện tại.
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

        // Đảm bảo sát thương dương không bị triệt tiêu hoàn toàn.
        reducedDamage = Math.max(1, reducedDamage);

        super.takeDamage(reducedDamage);

        updateEnrageState();

        if (!isDead()) {
            hurtAnimationEndTime =
                    System.currentTimeMillis()
                            + HURT_ANIMATION_DURATION;
        } else {
            moving = false;
            deathStarted = true;
            deathAnimationStartMs = System.currentTimeMillis();
            SoundService.play(SoundId.ENEMY_DEATH);
        }
    }

    // Tăng tốc độ di chuyển từ 2 lên 3 khi cuồng nộ.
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
        if (player == null || player.isDead() || isDead()) {
            moving = false;
            return;
        }

        updateEnrageState();
        moving = false;

        if (!canDetect(player)) {
            return;
        }

        faceToward(player);

        // Player nằm trong vùng tấn công.
        if (player.intersectsHurtBox(this)) {
            tryWretchAttack(player);
            return;
        }

        // Đuổi theo Player.
        double oldX = getX();
        double oldY = getY();

        chase(player, room);

        moving = Math.abs(getX() - oldX) > 0.01
                || Math.abs(getY() - oldY) > 0.01;
    }

    private void tryWretchAttack(Player player) {
        long now = System.nanoTime();

        long cooldown = enraged
                ? ENRAGED_ATTACK_COOLDOWN
                : BASE_ATTACK_COOLDOWN;
        if (hasAttacked && now - lastAttackTime < cooldown) {
            return;
        }

        attack(player);
        SoundService.play(SoundId.BOSS_SWISH, 0.8f);

        hasAttacked = true;
        lastAttackTime = now;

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
        if (isDead()) {
            return "death";
        }

        long now = System.currentTimeMillis();

        if (now < hurtAnimationEndTime) {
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
            case "death":
                return DEATH_FRAME_DURATION_MS;
            default:
                return 100;
        }
    }

    @Override
    public int resolveAnimFrameIndex(String state, int frameCount) {
        if ("death".equals(state) && frameCount > 1 && deathStarted) {
            int frame = (int) ((System.currentTimeMillis() - deathAnimationStartMs) / DEATH_FRAME_DURATION_MS);
            return Math.min(Math.max(0, frame), frameCount - 1);
        }
        return super.resolveAnimFrameIndex(state, frameCount);
    }

    @Override
    public boolean isRemovable() {
        if (!isDead()) {
            return false;
        }
        if (!deathStarted) {
            return true;
        }
        return System.currentTimeMillis() - deathAnimationStartMs >= (long) DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_MS;
    }
}

