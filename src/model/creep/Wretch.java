package model.creep;

import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import map.Room;
import model.Combatant;
import model.player.Player;

/**
 * Heavy armor-plated stalker creep that mitigates incoming damage based on
 * remaining HP percentage and enrages at half health.
 */
public class Wretch extends Creep {

    private static final int MAX_HP = 120;
    private static final int BASE_SPEED = 2;
    private static final int DAMAGE = 10;

    private static final double DETECTION_RANGE = Double.POSITIVE_INFINITY;
    private static final double HITBOX_RADIUS = 30.0;

    private static final long BASE_ATTACK_COOLDOWN = 1_500_000_000L;
    private static final long ENRAGED_ATTACK_COOLDOWN = 1_200_000_000L;

    private static final long ATTACK_ANIMATION_DURATION = 350L;
    private static final int DEATH_FRAME_COUNT = 4;
    private static final int DEATH_FRAME_DURATION_MS = 120;
    private static final long DEATH_ANIMATION_NANOS = (long) DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_MS * 1_000_000L;

    private boolean enraged;
    private boolean moving;
    private boolean hasAttacked;
    private long lastAttackTime;
    private long attackAnimationEndTime;

    public Wretch() {
        super("Wretch", MAX_HP, BASE_SPEED, DAMAGE, DETECTION_RANGE, HITBOX_RADIUS);
        setWidth(60);
        setHeight(60);
    }

    @Override
    protected LootTier getLootTier() {
        return LootTier.HEAVY;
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

        int reducedDamage = Math.max(1, damage * (100 - reductionPercent) / 100);
        super.takeDamage(reducedDamage);
        updateEnrageState();

        if (isDead()) {
            moving = false;
            startDeathAnimation();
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

        if (player.intersectsHurtBox(this)) {
            tryWretchAttack(player);
            return;
        }

        moving = chaseAndTrack(player, room);
    }

    private void tryWretchAttack(Player player) {
        long now = GameClock.nanos();
        long cooldown = enraged ? ENRAGED_ATTACK_COOLDOWN : BASE_ATTACK_COOLDOWN;
        if (hasAttacked && now - lastAttackTime < cooldown) {
            return;
        }

        attack(player);
        SoundService.play(SoundId.BOSS_SWISH, 0.8f);

        hasAttacked = true;
        lastAttackTime = now;
        attackAnimationEndTime = GameClock.millis() + ATTACK_ANIMATION_DURATION;
    }

    @Override
    public void attack(Combatant target) {
        if (target == null || target.isDead()) {
            return;
        }
        target.takeDamage(getBaseDamage());
    }

    @Override
    public String getSpriteKey() {
        return "wretch";
    }

    @Override
    public String getAnimState() {
        if (isDead()) {
            return "death";
        }
        if (isStaggered()) {
            return "hurt";
        }
        if (attackAnimationEndTime > 0 && GameClock.millis() < attackAnimationEndTime) {
            return "attack";
        }
        return moving ? "walk" : "idle";
    }

    @Override
    public int getAnimFrameDurationMs(String state) {
        return switch (state) {
            case "idle" -> 180;
            case "walk", "hurt" -> 100;
            case "attack" -> 90;
            case "death" -> DEATH_FRAME_DURATION_MS;
            default -> 100;
        };
    }

    @Override
    public int resolveAnimFrameIndex(String state, int frameCount) {
        if ("death".equals(state) && frameCount > 1 && isDeathStarted()) {
            return resolveDeathFrameIndex(frameCount, DEATH_FRAME_DURATION_MS);
        }
        return super.resolveAnimFrameIndex(state, frameCount);
    }

    @Override
    public boolean isRemovable() {
        return isDeathAnimationFinished(DEATH_ANIMATION_NANOS, false);
    }
}
