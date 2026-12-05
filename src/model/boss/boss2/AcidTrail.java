package model.boss.boss2;

import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import model.RoomEffect;
import model.player.Player;

import java.awt.Rectangle;

public class AcidTrail implements RoomEffect {

    private static final int SIZE = 42;
    private static final long DURATION_NANOS = 5_000_000_000L;

    private static final int DAMAGE_PER_TICK = 2;
    private static final long DAMAGE_INTERVAL_NANOS = 500_000_000L;

    private final double x;
    private final double y;

    private final long createdAt;
    private boolean hasDamaged;
    private long lastDamageTime;

    public AcidTrail(double x, double y) {
        this.x = x;
        this.y = y;

        this.createdAt = GameClock.nanos();
        this.lastDamageTime = 0L;
    }

    @Override
    public void update(Player player) {
        if (player == null || player.isDead() || isExpired()) {
            return;
        }
        if (!getBounds().intersects(getPlayerBounds(player))) {
            return;
        }
        player.getMovementEffects().applySlow(AcidTrail.class, 0.5, 2_000_000_000L);

        long now = GameClock.nanos();

        if (!hasDamaged || now - lastDamageTime >= DAMAGE_INTERVAL_NANOS) {
            SoundService.play(SoundId.ENEMY_ACID_SIZZLE);
            player.takeDamage(DAMAGE_PER_TICK, player.getCenterX() - x, player.getCenterY() - y);
            hasDamaged = true;
            lastDamageTime = now;
        }
    }

    private Rectangle getPlayerBounds(Player player) {
        return new Rectangle(
                (int) Math.floor(player.getX()),
                (int) Math.floor(player.getY()),
                player.getWidth(),
                player.getHeight()
        );
    }

    @Override
    public Rectangle getBounds() {
        return new Rectangle(
                (int) Math.round(x - SIZE / 2.0),
                (int) Math.round(y - SIZE / 2.0),
                SIZE,
                SIZE
        );
    }

    @Override
    public boolean isExpired() {
        return GameClock.nanos() - createdAt >= DURATION_NANOS;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }
}
