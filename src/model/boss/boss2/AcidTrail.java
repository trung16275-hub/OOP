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

    public AcidTrail(double x, double y) {
        this.x = x;
        this.y = y;

        this.createdAt = GameClock.nanos();
    }

    @Override
    public void update(Player player) {
        if (player == null || player.isDead() || isExpired()) {
            return;
        }
        if (!getBounds().intersects(player.getHurtBounds())) {
            return;
        }
        player.getMovementEffects().applySlow(AcidTrail.class, 0.5, 2_000_000_000L);

        if (player.tryConsumeAcidDamageCooldown(DAMAGE_INTERVAL_NANOS)) {
            SoundService.play(SoundId.ENEMY_ACID_SIZZLE);
            player.takeDamage(DAMAGE_PER_TICK, player.getCenterX() - x, player.getCenterY() - y);
        }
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
