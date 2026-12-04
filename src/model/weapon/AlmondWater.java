package model.weapon;

import audio.SoundId;
import audio.SoundService;
import java.util.List;
import java.util.function.Consumer;
import map.Room;
import model.Combatant;
import model.Enemy;
import model.player.Player;
import model.Projectile;
import model.boss.Boss4;

public class AlmondWater extends Weapon {
    private int usesLeft;
    private final double repelRadius;
    private final long durationNanos;

    public AlmondWater(int initialUses) {
        super("Almond Water", 0);
        this.usesLeft = initialUses;
        this.repelRadius = 180.0;
        this.durationNanos = 4_000_000_000L;
    }

    @Override
    public long getAttackCooldownNanos() {
        return 500_000_000L; // Hồi 0.5s để tránh bấm giữ Space làm tốn hết bình ngay lập tức
    }

    @Override
    public boolean tryAttack(Player player, Room room, Consumer<Projectile> spawnProjectile) {
        if (player == null || room == null) {
            return false;
        }
        return use(player, room.getEnemies());
    }

    public boolean use(Combatant player, List<Enemy> enemies) {
        if (usesLeft <= 0 || player == null) {
            return false;
        }

        usesLeft--;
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