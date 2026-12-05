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
    public static final String SPRITE_PATH = "/pickups/weapon/item_almondwater.png";
    public static final int MAX_USES = 5;
    private static final int THROW_DAMAGE = 10 ;
    private static final int BOTTLE_SIZE = 16;
    private static final double THROW_SPEED = 10.0;
    private int usesLeft;
    private final double repelRadius;
    private final long durationNanos;

    public AlmondWater(int initialUses) {
        super("Almond Water", THROW_DAMAGE);
        this.usesLeft = Math.min(MAX_USES, Math.max(0, initialUses));
        this.repelRadius = 180.0;
        this.durationNanos = 4_000_000_000L;
    }

    @Override
    public long getAttackCooldownNanos() {
        return 500_000_000L; // Hồi 0.5s để tránh bấm giữ Space làm tốn hết bình ngay lập tức
    }

    @Override
    public boolean tryAttack(Player player, Room room, Consumer<Projectile> spawnProjectile) {
        if (player == null || room == null || spawnProjectile == null || !use(player, room.getEnemies())) {
            return false;
        }
        spawnProjectile.accept(new Projectile(player.getCenterX(), player.getCenterY(),
                player.getAimX(), player.getAimY(), THROW_SPEED, getDamage(),
                BOTTLE_SIZE, Projectile.Kind.ALMOND_WATER));
        return true;
    }

    @Override
    public boolean consumeAmmo() {
        if (usesLeft <= 0) return false;
        usesLeft--;
        SoundService.play(SoundId.WEAPON_ALMOND_WATER);
        return true;
    }

    public boolean use(Combatant player, List<Enemy> enemies) {
        if (player == null || !consumeAmmo()) {
            return false;
        }

        double centerX = player.getX() + player.getWidth() / 2.0;
        double centerY = player.getY() + player.getHeight() / 2.0;

        if (enemies != null) {
            for (Enemy enemy : enemies) {
                if (enemy instanceof Boss4 boss4) {
                    boss4.onAlmondWaterUsed(centerX, centerY, repelRadius, durationNanos);
                    if (player instanceof Player target && target.isGrabbed() && !boss4.isGrabbingPlayer()) {
                        target.setGrabbed(false);
                    }
                }
            }
        }
        return true;
    }

    public void addUses(int amount) {
        if (amount > 0 && usesLeft < MAX_USES) {
            this.usesLeft = Math.min(MAX_USES, this.usesLeft + amount);
        }
    }

    public int getUsesLeft() {
        return usesLeft;
    }

    @Override
    public boolean tryStack(Weapon incoming) {
        if (incoming == this || !(incoming instanceof AlmondWater bottle) || usesLeft >= MAX_USES) {
            return false;
        }
        addUses(bottle.getUsesLeft());
        return true;
    }

    @Override
    public boolean usesInteractAnimationOnAttack() {
        return true;
    }

    @Override
    public boolean canUseWhileGrabbed() {
        return usesLeft > 0;
    }

    @Override
    public String getHoldAnimationKey() {
        return "player_almondwater.hold";
    }
}
