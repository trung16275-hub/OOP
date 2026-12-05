package model.combatant.enemy.creep;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.combatant.Combatant;
import model.combatant.player.Player;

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

    private boolean telegraphingSteam;
    private long steamTelegraphStartNanos;
    private long nextSteamTimeNanos;
    private boolean pouncing;
    private long pounceEndTimeNanos;
    private double steamDirX = 1.0;
    private double steamDirY = 0.0;

    private long nextMeleeTimeNanos;
    private long attackAnimationEndMs;
    private long deathAnimationStartMs;
    private boolean moving;

    public ScaldHound() {
        super("Scald-Hound", MAX_HP, BASE_SPEED, DAMAGE, DETECTION_RANGE, HITBOX_RADIUS);
        setWidth(64);
        setHeight(56);
    }

    @Override
    protected void onEntryGraceActive() {
        moving = false;
        telegraphingSteam = false;
        pouncing = false;
    }

    @Override
    protected void updateCreepBehavior(Player player, Room room) {
        if (player == null || player.isDead() || isDead() || isStaggered()) {
            moving = false;
            telegraphingSteam = false;
            pouncing = false;
            return;
        }

        moving = false;
        long now = System.nanoTime();

        if (telegraphingSteam) {
            if (now - steamTelegraphStartNanos >= STEAM_TELEGRAPH_NANOS) {
                executeSteamBurst(player);
                telegraphingSteam = false;
                pouncing = true;
                pounceEndTimeNanos = now + POUNCE_DURATION_NANOS;
                nextSteamTimeNanos = now + STEAM_COOLDOWN_NANOS;
                attackAnimationEndMs = System.currentTimeMillis() + ATTACK_ANIMATION_MS;
            }
            return;
        }

        if (pouncing) {
            if (now >= pounceEndTimeNanos) {
                pouncing = false;
            } else {
                double oldX = getX();
                double oldY = getY();
                move(steamDirX * POUNCE_SPEED_MULTIPLIER, steamDirY * POUNCE_SPEED_MULTIPLIER, room);
                moving = Math.hypot(getX() - oldX, getY() - oldY) > 0.05;
                return;
            }
        }

        if (!canDetect(player)) {
            return;
        }

        faceToward(player);
        double distance = distanceTo(player);

        if (distance <= STEAM_TRIGGER_RANGE && now >= nextSteamTimeNanos) {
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
            if (now >= nextMeleeTimeNanos) {
                attack(player);
                nextMeleeTimeNanos = now + MELEE_COOLDOWN_NANOS;
                attackAnimationEndMs = System.currentTimeMillis() + ATTACK_ANIMATION_MS;
            }
            return;
        }

        double oldX = getX();
        double oldY = getY();
        chase(player, room);
        moving = Math.hypot(getX() - oldX, getY() - oldY) > 0.05;
    }

    private void executeSteamBurst(Player player) {
        SoundService.play(SoundId.ENEMY_ACID_SPIT);
        java.awt.Rectangle hurt = player.getHurtBounds();
        double dx = hurt.getCenterX() - getCenterX();
        double dy = hurt.getCenterY() - getCenterY();
        double dist = Math.hypot(dx, dy);
        if (isCircleIntersectingHurtBox(getCenterX(), getCenterY(), STEAM_CONE_RANGE, player) && dist > 0.001) {
            double dot = (dx / dist) * steamDirX + (dy / dist) * steamDirY;
            if (dot >= Math.cos(STEAM_CONE_HALF_ANGLE_RAD)) {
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
                (System.nanoTime() - steamTelegraphStartNanos) / (double) STEAM_TELEGRAPH_NANOS));
    }

    public double getSteamDirX() {
        return steamDirX;
    }

    public double getSteamDirY() {
        return steamDirY;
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
            deathAnimationStartMs = System.currentTimeMillis();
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
            if (deathAnimationStartMs == 0) {
                deathAnimationStartMs = System.currentTimeMillis();
            }
            return "death";
        }
        if (isStaggered()) {
            return "hurt";
        }
        if (System.currentTimeMillis() < attackAnimationEndMs || pouncing) {
            return "attack";
        }
        if (moving) {
            return "walk";
        }
        return "idle";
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
            if (deathAnimationStartMs == 0) {
                deathAnimationStartMs = System.currentTimeMillis();
            }
            int frame = (int) ((System.currentTimeMillis() - deathAnimationStartMs) / DEATH_FRAME_DURATION_MS);
            return Math.min(frame, frameCount - 1);
        }
        return super.resolveAnimFrameIndex(state, frameCount);
    }

    @Override
    public boolean isRemovable() {
        if (!isDead()) {
            return false;
        }
        if (deathAnimationStartMs == 0) {
            deathAnimationStartMs = System.currentTimeMillis();
        }
        return System.currentTimeMillis() - deathAnimationStartMs >= (long) DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_MS;
    }
}
