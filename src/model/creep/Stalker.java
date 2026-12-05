
package model.creep;

import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import map.Room;
import model.CombatTelegraph;
import model.Combatant;
import model.player.Player;

import java.util.List;

public class Stalker extends Creep {

    private static final int MAX_HP = 60;
    private static final int SPEED = 3;
    private static final int DAMAGE = 8;

    private static final double DETECTION_RANGE = 280.0;

    private static final long ATTACK_WINDUP_NANOS = 250_000_000L;
    private static final long ATTACK_COOLDOWN_NANOS = 1_500_000_000L;
    private static final long STUN_DURATION_MS = 300L;

    private static final long ATTACK_ANIMATION_NANOS = 350_000_000L;

    private boolean hasAttacked;
    private long lastAttackTime;
    private boolean windupActive;
    private long windupStartNanos;
    private boolean attackAnimActive;
    private long attackAnimationEndTime;

    private boolean aggressive;
    private boolean moving;

    public Stalker() {
        super("Stalker", MAX_HP, SPEED, DAMAGE,
                DETECTION_RANGE, 24);

        setWidth(48);
        setHeight(48);
    }

    public boolean isAggressive() {
        return aggressive;
    }

    /**
     * Khi nhận sát thương, Stalker lập tức chuyển sang trạng thái hung hãn.
     */
    @Override
    public void takeDamage(int damage) {
        if (damage <= 0 || isDead()) {
            return;
        }

        super.takeDamage(damage);

        if (!isDead() && !aggressive) {
            aggressive = true;
            SoundService.play(SoundId.ENEMY_CREEP_AGGRO);
        } else if (isDead()) {
            windupActive = false;
            SoundService.play(SoundId.ENEMY_DEATH);
        }
    }

    @Override
    public void updateBehavior(Player player, Room room) {
        if (player == null || player.isDead() || isDead() || isStaggered() || isInRoomEntryGrace()) {
            moving = false;
            windupActive = false;
            return;
        }

        moving = false;
        long now = GameClock.nanos();

        if (windupActive) {
            if (now - windupStartNanos >= ATTACK_WINDUP_NANOS) {
                windupActive = false;
                hasAttacked = true;
                lastAttackTime = now;
                if (isWithinHitbox(player)) {
                    attack(player);
                    attackAnimActive = true;
                    attackAnimationEndTime = now + ATTACK_ANIMATION_NANOS;
                }
            }
            return;
        }

        if (!canDetect(player)) {
            return;
        }

        if (!aggressive) {
            aggressive = true;
            SoundService.play(SoundId.ENEMY_CREEP_AGGRO);
        }

        faceToward(player);

        // Đến đủ gần thì vào thế vồ ngắn có cảnh báo trước khi gây stun.
        if (isWithinHitbox(player)) {
            if (!hasAttacked || now - lastAttackTime >= ATTACK_COOLDOWN_NANOS) {
                windupActive = true;
                windupStartNanos = now;
            }
            return;
        }

        moving = chaseAndTrack(player, room);
    }

    @Override
    public List<CombatTelegraph> getTelegraphs() {
        if (isDead() || !windupActive) {
            return List.of();
        }
        double progress = Math.min(1.0, Math.max(0.0,
                (GameClock.nanos() - windupStartNanos) / (double) ATTACK_WINDUP_NANOS));
        return List.of(new CombatTelegraph.Circle(
                getCenterX(),
                getCenterY(),
                getHitboxRadius(),
                progress,
                false
        ));
    }

    @Override
    public void attack(Combatant target) {
        if (target instanceof Player player && dealNormalAttackDamage(player)) {
            player.applyStun(STUN_DURATION_MS);
        }
    }

    @Override
    public String getSpriteKey() {
        return "stalker";
    }

    @Override
    public int getAnimFrameDurationMs(String state) {
        return switch (state) {
            case "run" -> 100;
            case "attack" -> 90;
            case "hurt" -> 80;
            default -> 220;
        };
    }

    @Override
    public String getAnimState() {
        long now = GameClock.nanos();

        if (isStaggered()) {
            return "hurt";
        }

        if (attackAnimActive && now - attackAnimationEndTime < 0L) {
            return "attack";
        }
        attackAnimActive = false;

        if (moving) {
            return "run";
        }

        return "idle";
    }
}
