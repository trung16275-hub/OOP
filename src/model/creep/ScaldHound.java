package model.creep;

import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import map.Room;
import map.RoomPhysics;
import model.CombatTelegraph;
import model.Combatant;
import model.player.Player;

import java.util.List;

/**
 * Floor 2 area-denial rusher: telegraphs a scalding steam cone before venting and pouncing forward.
 */
public class ScaldHound extends Creep {

    private static final int MAX_HP = 75;
    private static final int BASE_SPEED = 3;
    private static final int DAMAGE = 12;

    private static final double DETECTION_RANGE = 310.0;
    private static final double HITBOX_RADIUS = 24.0;

    public static final double STEAM_CONE_RANGE = 150.0;
    public static final double STEAM_CONE_HALF_ANGLE_RAD = Math.toRadians(32.0);
    private static final double STEAM_TRIGGER_RANGE = 145.0;
    private static final long STEAM_TELEGRAPH_NANOS = 400_000_000L;
    private static final long STEAM_COOLDOWN_NANOS = 3_500_000_000L;
    private static final long POUNCE_DURATION_NANOS = 220_000_000L;
    private static final double POUNCE_SPEED_MULTIPLIER = 1.8;
    private static final long STEAM_SLOW_NANOS = 350_000_000L;
    private static final double STEAM_SLOW_MULTIPLIER = 0.65;

    private static final long MELEE_COOLDOWN_NANOS = 1_200_000_000L;
    private static final long ATTACK_ANIMATION_MS = 360L;

    private static final int DEATH_FRAME_COUNT = 4;
    private static final int DEATH_FRAME_DURATION_MS = 120;
    private static final long DEATH_ANIMATION_NANOS = (long) DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_MS * 1_000_000L;

    private boolean telegraphingSteam;
    private long steamTelegraphStartNanos;
    private boolean hasUsedSteam;
    private long lastSteamTimeNanos;
    private boolean pouncing;
    private long pounceEndTimeNanos;
    private double steamDirX = 1.0;
    private double steamDirY = 0.0;

    private boolean hasMeleeAttacked;
    private long lastMeleeTimeNanos;
    private long attackAnimationEndMs;
    private boolean moving;

    public ScaldHound() {
        super("Scald-Hound", MAX_HP, BASE_SPEED, DAMAGE, DETECTION_RANGE, HITBOX_RADIUS);
        setWidth(64);
        setHeight(56);
    }

    @Override
    protected LootTier getLootTier() {
        return LootTier.HEAVY;
    }

    @Override
    public void updateBehavior(Player player, Room room) {
        if (player == null || player.isDead() || isDead() || isStaggered()) {
            moving = false;
            telegraphingSteam = false;
            pouncing = false;
            return;
        }

        moving = false;
        long now = GameClock.nanos();

        if (telegraphingSteam) {
            if (now - steamTelegraphStartNanos >= STEAM_TELEGRAPH_NANOS) {
                executeSteamBurst(player, room);
                telegraphingSteam = false;
                pouncing = true;
                pounceEndTimeNanos = now + POUNCE_DURATION_NANOS;
                hasUsedSteam = true;
                lastSteamTimeNanos = now;
                attackAnimationEndMs = GameClock.millis() + ATTACK_ANIMATION_MS;
            }
            return;
        }

        if (pouncing) {
            if (now - pounceEndTimeNanos >= 0L) {
                pouncing = false;
            } else {
                moving = moveAndTrack(steamDirX * POUNCE_SPEED_MULTIPLIER,
                        steamDirY * POUNCE_SPEED_MULTIPLIER, room);
                return;
            }
        }

        if (!canDetect(player)) {
            return;
        }

        faceToward(player);
        double distance = distanceTo(player);

        if (distance <= STEAM_TRIGGER_RANGE && (!hasUsedSteam || now - lastSteamTimeNanos >= STEAM_COOLDOWN_NANOS)) {
            double dx = player.getCenterX() - getCenterX();
            double dy = player.getCenterY() - getCenterY();
            double len = Math.hypot(dx, dy);
            if (len > 0.001) {
                steamDirX = dx / len;
                steamDirY = dy / len;
                telegraphingSteam = true;
                steamTelegraphStartNanos = now;
                return;
            }
        }

        if (isWithinHitbox(player)) {
            if (!hasMeleeAttacked || now - lastMeleeTimeNanos >= MELEE_COOLDOWN_NANOS) {
                attack(player);
                hasMeleeAttacked = true;
                lastMeleeTimeNanos = now;
                attackAnimationEndMs = GameClock.millis() + ATTACK_ANIMATION_MS;
            }
            return;
        }

        moving = chaseAndTrack(player, room);
    }

    private void executeSteamBurst(Player player, Room room) {
        SoundService.play(SoundId.ENEMY_ACID_SPIT);
        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double dist = Math.hypot(dx, dy);
        if (dist <= STEAM_CONE_RANGE && dist > 0.001) {
            double dot = (dx / dist) * steamDirX + (dy / dist) * steamDirY;
            if (dot >= Math.cos(STEAM_CONE_HALF_ANGLE_RAD)
                    && RoomPhysics.hasLineOfSight(
                            room, getCenterX(), getCenterY(), player.getCenterX(), player.getCenterY())) {
                player.takeDamage(getBaseDamage(), this);
                player.getMovementEffects().applySlow(this, STEAM_SLOW_MULTIPLIER, STEAM_SLOW_NANOS);
            }
        }
    }

    public boolean isTelegraphingSteam() {
        return !isDead() && telegraphingSteam;
    }

    public double getSteamTelegraphProgress() {
        if (!telegraphingSteam) {
            return 0.0;
        }
        return Math.min(1.0, Math.max(0.0,
                (GameClock.nanos() - steamTelegraphStartNanos) / (double) STEAM_TELEGRAPH_NANOS));
    }

    @Override
    public List<CombatTelegraph> getTelegraphs() {
        if (!isTelegraphingSteam()) {
            return List.of();
        }
        return List.of(new CombatTelegraph.Cone(
                getCenterX(),
                getCenterY(),
                steamDirX,
                steamDirY,
                STEAM_CONE_RANGE,
                STEAM_CONE_HALF_ANGLE_RAD,
                getSteamTelegraphProgress()
        ));
    }

    @Override
    public void attack(Combatant target) {
        if (target instanceof Player player) {
            dealNormalAttackDamage(player);
        }
    }

    @Override
    public void takeDamage(int damage) {
        if (damage <= 0 || isDead()) {
            return;
        }
        super.takeDamage(damage);
        if (isDead()) {
            telegraphingSteam = false;
            pouncing = false;
            startDeathAnimation();
            SoundService.play(SoundId.ENEMY_DEATH);
        }
    }

    @Override
    public String getSpriteKey() {
        return "scald_hound";
    }

    @Override
    public String getAnimState() {
        if (isDead()) {
            startDeathAnimation();
            return "death";
        }
        if (isStaggered()) {
            return "hurt";
        }
        if ((attackAnimationEndMs > 0 && GameClock.millis() < attackAnimationEndMs) || pouncing) {
            return "attack";
        }
        return moving ? "walk" : "idle";
    }

    @Override
    public int getAnimFrameDurationMs(String state) {
        return switch (state) {
            case "walk" -> 95;
            case "attack" -> 90;
            case "hurt" -> 80;
            case "death" -> DEATH_FRAME_DURATION_MS;
            default -> 170;
        };
    }

    @Override
    public int resolveAnimFrameIndex(String state, int frameCount) {
        if ("death".equals(state) && frameCount > 1) {
            return resolveDeathFrameIndex(frameCount, DEATH_FRAME_DURATION_MS);
        }
        return super.resolveAnimFrameIndex(state, frameCount);
    }

    @Override
    public boolean isRemovable() {
        return isDeathAnimationFinished(DEATH_ANIMATION_NANOS, true);
    }
}
