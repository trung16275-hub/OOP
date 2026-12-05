package model.boss.boss2;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.RoomEffect;
import model.boss.BossEncounterMember;
import model.creep.Creep;
import model.pickup.Pickup;
import model.player.Player;

import java.awt.geom.Point2D;
import java.util.List;
import java.util.function.Consumer;

public class Boss2Minion extends Creep implements BossEncounterMember {

    private static final int MAX_HP = 36;
    private static final int SPEED = 3;
    private static final int DAMAGE = 5;

    private static final double DETECTION_RANGE = 500;
    private static final double HITBOX_RADIUS = 25.0;

    private static final int WIDTH = 55;
    private static final int HEIGHT = 55;

    private static final int DEATH_FRAME_COUNT = 8;
    private static final int DEATH_FRAME_DURATION_MS = 110;
    private static final long DEATH_ANIMATION_DURATION = (long) DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_MS * 1_000_000L;

    private boolean moving;
    private Point2D.Double lastTrailPosition;

    public Boss2Minion(double x, double y) {
        super(
                "Boss 2 Minion",
                MAX_HP,
                SPEED,
                DAMAGE,
                DETECTION_RANGE,
                HITBOX_RADIUS
        );

        setX(x);
        setY(y);
        setWidth(WIDTH);
        setHeight(HEIGHT);
        lastTrailPosition = new Point2D.Double(x, y);
    }

    @Override
    public String getHealthBarTitle() {
        return "The Boiler Cathedral [PHÂN THÂN]";
    }

    @Override
    public void onRoomEntered() {
        lastTrailPosition = null;
    }

    @Override
    public void updateRoomEffects(Consumer<RoomEffect> spawnEffect) {
        if (isDead() || spawnEffect == null) {
            return;
        }
        if (lastTrailPosition == null) {
            lastTrailPosition = new Point2D.Double(getX(), getY());
        } else if (lastTrailPosition.distance(getX(), getY()) >= 20) {
            spawnEffect.accept(new AcidTrail(lastTrailPosition.x + getWidth() / 2.0,
                    lastTrailPosition.y + getHeight() / 2.0));
            lastTrailPosition.setLocation(getX(), getY());
        }
    }

    @Override
    public void updateBehavior(Player player, Room room) {
        if (isDead() || player == null || player.isDead() || isStaggered()) {
            moving = false;
            return;
        }

        if (!canDetect(player)) {
            moving = false;
            return;
        }

        faceToward(player);
        moving = chaseAndTrack(player, room);
        tryContactAttack(player);
    }

    @Override
    public void takeDamage(int damage) {
        if (damage <= 0 || isDead()) {
            return;
        }
        super.takeDamage(damage);
        if (isDead()) {
            moving = false;
            startDeathAnimation();
            SoundService.play(SoundId.ENEMY_DEATH);
        }
    }

    @Override
    public String getSpriteKey() {
        return "boss2";
    }

    @Override
    public String getAnimState() {
        if (isDead()) {
            return "death";
        }
        return isStaggered() ? "hurt" : moving ? "run" : "idle";
    }

    @Override
    public int getAnimFrameDurationMs(String state) {
        if ("death".equals(state)) {
            return DEATH_FRAME_DURATION_MS;
        }
        return "run".equals(state) ? 110 : 220;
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
        return isDeathAnimationFinished(DEATH_ANIMATION_DURATION, false);
    }

    @Override
    public List<Pickup> createDeathDrops(Room room) {
        return Boss2.createFinalAk47Drop(this, room);
    }
}
