package model.combatant.enemy.creep;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.combatant.Combatant;
import model.combatant.player.Player;
import model.weapon.firearm.Ak47;

public final class Faceling extends Creep {
    private static final int MAX_HP = 60;
    private static final int SPEED = 3;
    private static final int DAMAGE = 8;
    private static final double DETECTION_RANGE = 280.0;
    private static final long ATTACK_COOLDOWN_NANOS = 1_500_000_000L;
    private static final long ATTACK_ANIMATION_NANOS = 350_000_000L;
    private static final long STUN_DURATION_MS = 300L;
    private static final int DEATH_FRAMES = 4;
    private static final int DEATH_FRAME_DURATION_MS = 110;

    private long nextAttackTime;
    private long attackAnimationEndTime;
    private boolean aggressive;
    private boolean moving;

    public Faceling() {
        super("Faceling", MAX_HP, SPEED, DAMAGE, DETECTION_RANGE, 24);
        setWidth(48);
        setHeight(48);
    }

    @Override
    public String getSpriteKey() {
        return "faceling";
    }

    @Override
    public void takeDamage(int damage) {
        if (damage <= 0 || isDead()) {
            return;
        }
        super.takeDamage(damage);
        if (isDead()) {
            startDeathAnimation();
            SoundService.play(SoundId.ENEMY_DEATH);
        } else if (!aggressive) {
            aggressive = true;
            SoundService.play(SoundId.ENEMY_CREEP_AGGRO);
        }
    }

    @Override
    protected void onEntryGraceActive() {
        moving = false;
    }

    @Override
    protected void updateCreepBehavior(Player player, Room room) {
        moving = false;
        if (player == null || player.isDead() || isDead() || isStaggered()) {
            return;
        }
        // Faceling ignores the player until attacked or until it sees an AK47.
        if (!aggressive && !(player.getCurrentWeapon() instanceof Ak47)) {
            return;
        }
        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double distance = Math.hypot(dx, dy);
        if (distance > getDetectionRange()) {
            return;
        }

        faceToward(player);
        if (isWithinHitbox(player)) {
            long now = System.nanoTime();
            if (now >= nextAttackTime) {
                attack(player);
                nextAttackTime = now + ATTACK_COOLDOWN_NANOS;
                attackAnimationEndTime = now + ATTACK_ANIMATION_NANOS;
            }
            return;
        }
        if (distance == 0) {
            return;
        }

        double oldX = getX();
        double oldY = getY();
        chase(player, room);
        moving = Math.abs(getX() - oldX) > 0.01 || Math.abs(getY() - oldY) > 0.01;
    }

    @Override
    public void attack(Combatant target) {
        if (target instanceof Player player && dealNormalAttackDamage(player)) {
            player.applyStun(STUN_DURATION_MS);
        }
    }

    @Override
    public String getAnimState() {
        if (isDead()) return "death";
        if (isStaggered()) return "hurt";
        if (System.nanoTime() < attackAnimationEndTime) return "attack";
        return moving ? "run" : "idle";
    }

    @Override
    public int getAnimFrameDurationMs(String state) {
        return switch (state) {
            case "run" -> 100;
            case "attack" -> 90;
            case "hurt" -> 80;
            case "death" -> DEATH_FRAME_DURATION_MS;
            default -> 220;
        };
    }

    @Override
    public int resolveAnimFrameIndex(String state, int frameCount) {
        if ("death".equals(state)) {
            return resolveDeathFrameIndex(frameCount, DEATH_FRAME_DURATION_MS);
        }
        return super.resolveAnimFrameIndex(state, frameCount);
    }

    @Override
    public boolean isRemovable() {
        return isDeathAnimationFinished(DEATH_FRAMES * DEATH_FRAME_DURATION_MS * 1_000_000L, false);
    }
}
