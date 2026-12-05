package model.combatant.enemy.boss.boss2;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.combatant.Projectile;
import model.combatant.RoomEffect;
import model.combatant.enemy.boss.BossEncounterMember;
import model.combatant.enemy.creep.Creep;
import model.pickup.Pickup;
import model.combatant.player.Player;

import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.List;
import java.util.function.Consumer;

public class Boss2Minion extends Creep implements BossEncounterMember {

    private static final int MAX_HP = 85;
    private static final int BASE_SPEED = 3;
    private static final int FRENZY_SPEED = 4;
    private static final int DAMAGE = 7;
    private static final int ACID_DAMAGE = 9;
    private static final double ACID_SPEED = 6.2;
    private static final int ACID_SIZE = 11;
    private static final double SPIT_RANGE = 420.0;
    private static final long SPIT_COOLDOWN_NORMAL = 2_700_000_000L;
    private static final long SPIT_COOLDOWN_FRENZY = 1_850_000_000L;
    private static final double TRAIL_DROP_DISTANCE = 42.0;

    private static final double DETECTION_RANGE = 650;
    private static final double HITBOX_RADIUS = 26.0;

    private static final int WIDTH = 55;
    private static final int HEIGHT = 55;

    private static final int DEATH_FRAME_COUNT = 8;
    private static final int DEATH_FRAME_DURATION_MS = 110;
    private static final long DEATH_ANIMATION_DURATION = (long) DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_MS * 1_000_000L;

    private final int flankSign;
    private boolean moving;
    private boolean seenSibling;
    private boolean frenzied;
    private long attackAnimEndNanos;
    private Point2D.Double lastTrailPosition;

    public Boss2Minion(double x, double y) {
        this(x, y, 1);
    }

    public Boss2Minion(double x, double y, int flankSign) {
        super(
                "Boss 2 Minion",
                MAX_HP,
                BASE_SPEED,
                DAMAGE,
                DETECTION_RANGE,
                HITBOX_RADIUS
        );

        this.flankSign = flankSign >= 0 ? 1 : -1;
        setX(x);
        setY(y);
        setWidth(WIDTH);
        setHeight(HEIGHT);
        lastTrailPosition = new Point2D.Double(x, y);
    }

    public boolean isFrenzied() {
        return frenzied;
    }

    @Override
    public int getSpeed() {
        return frenzied ? FRENZY_SPEED : BASE_SPEED;
    }

    @Override
    public String getHealthBarTitle() {
        return frenzied ? "The Boiler Cathedral [CUỒNG NỘ]" : "The Boiler Cathedral [PHÂN THÂN]";
    }

    @Override
    public boolean isHealthBarEnraged() {
        return frenzied;
    }

    @Override
    public void onRoomEntered() {
        super.onRoomEntered();
        lastTrailPosition = null;
    }

    @Override
    public void updateRoomEffects(Consumer<RoomEffect> spawnEffect) {
        if (isDead() || spawnEffect == null) {
            return;
        }
        if (lastTrailPosition == null) {
            lastTrailPosition = new Point2D.Double(getX(), getY());
        } else if (lastTrailPosition.distance(getX(), getY()) >= TRAIL_DROP_DISTANCE) {
            spawnEffect.accept(new AcidTrail(lastTrailPosition.x + getWidth() / 2.0,
                    lastTrailPosition.y + getHeight() / 2.0));
            lastTrailPosition.setLocation(getX(), getY());
        }
    }

    @Override
    protected void onEntryGraceActive() {
        moving = false;
    }

    @Override
    protected void updateCreepBehavior(Player player, Room room) {
        if (isDead() || player == null || player.isDead() || isStaggered()) {
            moving = false;
            return;
        }

        if (room != null && room.getEnemies() != null) {
            long livingMinions = room.getEnemies().stream()
                    .filter(e -> e instanceof Boss2Minion && !e.isDead())
                    .count();
            if (livingMinions >= 2) {
                seenSibling = true;
            } else if (seenSibling && !frenzied && livingMinions == 1) {
                frenzied = true;
                SoundService.play(SoundId.BOSS2_ROAR);
            }
        }

        if (!canDetect(player)) {
            moving = false;
            return;
        }

        faceToward(player);
        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double distance = Math.hypot(dx, dy);

        if (distance > 115.0 && distance > 0.001) {
            double baseAngle = Math.atan2(dy, dx) + flankSign * Math.toRadians(36.0);
            double fx = Math.cos(baseAngle);
            double fy = Math.sin(baseAngle);
            moving = moveWithSteering(fx, fy, room) || chaseAndTrack(player, room);
        } else {
            moving = chaseAndTrack(player, room);
        }

        tryContactAttack(player);

        if (distance <= SPIT_RANGE && distance > 40.0
                && hasLineOfSight(room, getCenterX(), getCenterY(), player.getCenterX(), player.getCenterY())) {
            long cooldown = frenzied ? SPIT_COOLDOWN_FRENZY : SPIT_COOLDOWN_NORMAL;
            requestAction(cooldown, (currentRoom, spawnProjectile) -> {
                if (spawnProjectile == null || player.isDead()) {
                    return false;
                }
                double sx = getCenterX();
                double sy = getCenterY();
                double tx = player.getCenterX() - sx;
                double ty = player.getCenterY() - sy;
                if (tx == 0 && ty == 0) {
                    return false;
                }
                SoundService.play(SoundId.ENEMY_ACID_SPIT);
                attackAnimEndNanos = System.nanoTime() + 300_000_000L;
                spawnProjectile.accept(new Projectile(
                        sx, sy, tx, ty,
                        ACID_SPEED, ACID_DAMAGE, ACID_SIZE, Projectile.Kind.ACID));
                return true;
            });
        }
    }

    private static boolean hasLineOfSight(Room room, double x1, double y1, double x2, double y2) {
        if (room == null) {
            return true;
        }
        double dist = Math.hypot(x2 - x1, y2 - y1);
        int steps = Math.max(1, (int) Math.ceil(dist / 4.0));
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            double px = x1 + (x2 - x1) * t;
            double py = y1 + (y2 - y1) * t;
            if (room.checkCollision(new Rectangle((int) Math.round(px) - 2, (int) Math.round(py) - 2, 4, 4))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public String getAnimState() {
        if (isDead()) {
            return "death";
        }
        if (isStaggered()) {
            return "hurt";
        }
        if (attackAnimEndNanos > 0L && System.nanoTime() < attackAnimEndNanos) {
            return "attack";
        }
        return moving ? "run" : "idle";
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
