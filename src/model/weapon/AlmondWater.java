package model.weapon;

import audio.SoundId;
import audio.SoundService;
import java.util.List;
import java.util.function.Consumer;
import map.Room;
import model.Combatant;
import model.Enemy;
import model.Projectile;
import model.boss.Boss4;
import model.player.Player;

public class AlmondWater extends Weapon {
    private static final long OPEN_ANIM_DURATION_NANOS = 480_000_000L; // 6 frame * 80ms

    private int usesLeft;
    private final double repelRadius;
    private final long durationNanos;
    private long lastUsedTimeNanos = 0L;

    public AlmondWater(int initialUses) {
        super("Almond Water", 0);
        this.usesLeft = initialUses;
        this.repelRadius = 180.0;
        this.durationNanos = 4_000_000_000L;
    }

    @Override
    public long getAttackCooldownNanos() {
        return 600_000_000L;
    }

    @Override
    public boolean tryAttack(Player attacker, Room room, Consumer<Projectile> spawnProjectile) {
        if (attacker == null || room == null) {
            return false;
        }
        return use(attacker, room.getEnemies());
    }

    public boolean use(Combatant player, List<Enemy> enemies) {
        if (usesLeft <= 0 || player == null) {
            return false;
        }

        usesLeft--;
        lastUsedTimeNanos = System.nanoTime();
        SoundService.play(SoundId.WEAPON_ALMOND_WATER);

        double centerX = player.getX() + player.getWidth() / 2.0;
        double centerY = player.getY() + player.getHeight() / 2.0;

        if (enemies != null) {
            for (Enemy enemy : enemies) {
                if (enemy instanceof Boss4 boss4) {
                    boss4.onAlmondWaterUsed(centerX, centerY, repelRadius, durationNanos);
                }
            }
        }
        return true;
    }

    public boolean isOpeningAnimationActive() {
        return lastUsedTimeNanos > 0L
                && (System.nanoTime() - lastUsedTimeNanos) < OPEN_ANIM_DURATION_NANOS;
    }

    public int getOpenFrameIndex(int frameCount) {
        if (lastUsedTimeNanos <= 0L || frameCount <= 0) return 0;
        long elapsed = Math.max(0L, System.nanoTime() - lastUsedTimeNanos);
        long perFrame = OPEN_ANIM_DURATION_NANOS / frameCount;
        int idx = (int) (elapsed / Math.max(1L, perFrame));
        return Math.min(idx, frameCount - 1);
    }

    public boolean isAuraActive() {
        return lastUsedTimeNanos > 0L
                && (System.nanoTime() - lastUsedTimeNanos) < durationNanos;
    }

    public double getAuraProgress() {
        if (lastUsedTimeNanos <= 0L) return 1.0;
        return Math.min(1.0, (double) (System.nanoTime() - lastUsedTimeNanos) / durationNanos);
    }

    public void addUses(int amount) {
        if (amount > 0) {
            this.usesLeft += amount;
        }
    }

    public int getUsesLeft() {
        return usesLeft;
    }

    public double getRepelRadius() {
        return repelRadius;
    }
}