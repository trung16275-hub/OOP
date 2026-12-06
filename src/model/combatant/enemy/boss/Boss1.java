package model.combatant.enemy.boss;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.combatant.CombatTelegraph;
import model.pickup.FirearmPickup;
import model.pickup.Pickup;
import model.combatant.player.Player;
import model.prop.RoomProp;
import model.weapon.firearm.Shotgun;

import java.awt.*;
import java.util.List;

public class Boss1 extends Boss {

    private static final String DEFAULT_NAME = "The Fluorescent Sovereign";
    private static final int DEFAULT_MAX_HP = 320;
    private static final int DEFAULT_SPEED = 3;
    private static final int DEFAULT_BASE_DAMAGE = 30;
    private static final double DEFAULT_DETECTION_RANGE = 900;
    private static final double DEFAULT_HITBOX_RADIUS = 76;
    private static final int DEFAULT_WIDTH = 180;
    private static final int DEFAULT_HEIGHT = 180;

    // Skill 1: Lao tới
    private static final double DASH_MIN_RANGE = 130;
    private static final double DASH_MAX_RANGE = 420;
    private static final double DASH_PREVIEW_LENGTH = 260.0;
    private static final int DASH_HALF_WIDTH = 26;
    private static final long DASH_WINDUP_NANOS = 600_000_000L;
    private static final long ENRAGED_DASH_WINDUP_NANOS = 500_000_000L;
    private static final long DASH_DURATION = 350_000_000L;
    private static final long DASH_COOLDOWN = 5_000_000_000L;
    private static final long ENRAGED_DASH_COOLDOWN = 4_000_000_000L;
    private static final double DASH_SPEED_MULTIPLIER = 5.5;
    private static final int DASH_DAMAGE = 10;

    // Skill 2: Vồ áp sát
    private static final long LUNGE_WINDUP_NANOS = 480_000_000L;
    private static final long ENRAGED_LUNGE_WINDUP_NANOS = 400_000_000L;
    private static final long LUNGE_DURATION = 400_000_000L;
    private static final long LUNGE_COOLDOWN = 2_500_000_000L;
    private static final long ENRAGED_LUNGE_COOLDOWN = 2_000_000_000L;
    private static final double LUNGE_SPEED_MULTIPLIER = 3.0;
    private static final int LUNGE_DAMAGE = 14;
    private static final double LUNGE_TRIGGER_DISTANCE = 100;
    private static final double LUNGE_TELEGRAPH_RADIUS = 105.0;

    // Recovery windows
    private static final long DASH_RECOVER_NANOS = 700_000_000L;
    private static final long LUNGE_RECOVER_NANOS = 720_000_000L;
    private static final long WALL_SLAM_RECOVER_NANOS = 950_000_000L;

    private enum BossState {
        IDLE,
        CHASE,
        DASH_WINDUP,
        DASH_STRIKE,
        LUNGE_WINDUP,
        LUNGE_BITE,
        RECOVER,
        DEATH
    }

    private BossState state = BossState.IDLE;

    private long stateStartTime;
    private long recoverDurationNanos;
    private static final long DEATH_ANIMATION_DURATION_MS = 1120;
    private long lastDashTime;
    private long lastLungeTime;

    private boolean hasUsedDash;
    private boolean hasUsedLunge;

    private double lockedDirX;
    private double lockedDirY;

    private boolean dashHit;
    private boolean lungeHit;




    public Boss1() {
        this(DEFAULT_HITBOX_RADIUS);
    }

    public Boss1(double hitboxRadius) {
        super(
                DEFAULT_NAME,
                DEFAULT_MAX_HP,
                DEFAULT_SPEED,
                DEFAULT_BASE_DAMAGE,
                DEFAULT_DETECTION_RANGE,
                hitboxRadius
        );

        setWidth(DEFAULT_WIDTH);
        setHeight(DEFAULT_HEIGHT);
    }



    @Override
    public void onRoomEntered() {
        if (!isDead()) {
            SoundService.play(SoundId.BOSS1_ROAR);
        }
    }

    @Override
    protected void onDamaged() {
        super.onDamaged();
        if (isDead()) {
            state = BossState.DEATH;
            stateStartTime = System.nanoTime();
            SoundService.play(SoundId.BOSS_DEATH_ROAR);
        }
    }




    @Override
    public void updateBehavior(Player player, Room room) {
        long now = System.nanoTime();

        // Boss đã chết: không cập nhật AI nữa
        if (isDead()) {
            if (state != BossState.DEATH) {
                state = BossState.DEATH;
                stateStartTime = now;
            }
            return;
        }

        // 3. Player không hợp lệ
        if (player == null || player.isDead()) {
            state = BossState.IDLE;
            return;
        }

        double distance = distanceTo(player);

        // 4. Ưu tiên hoàn thành windup / skill / hồi phục đang chạy
        if (state == BossState.DASH_WINDUP) {
            long windup = isEnraged() ? ENRAGED_DASH_WINDUP_NANOS : DASH_WINDUP_NANOS;
            if (now - stateStartTime >= windup) {
                beginDash(now);
                updateDash(player, room, now);
            }
            return;
        }

        if (state == BossState.DASH_STRIKE) {
            updateDash(player, room, now);
            return;
        }

        if (state == BossState.LUNGE_WINDUP) {
            long windup = isEnraged() ? ENRAGED_LUNGE_WINDUP_NANOS : LUNGE_WINDUP_NANOS;
            if (now - stateStartTime >= windup) {
                beginLunge(now);
                updateLunge(player, room, now);
            }
            return;
        }

        if (state == BossState.LUNGE_BITE) {
            updateLunge(player, room, now);
            return;
        }

        if (state == BossState.RECOVER) {
            if (now - stateStartTime >= recoverDurationNanos) {
                state = BossState.CHASE;
            }
            return;
        }

        // 5. Boss không phát hiện Player
        if (!canDetect(player)) {
            state = BossState.IDLE;
            return;
        }

        // 6. Chỉ quay hướng Player khi không thực hiện skill
        faceToward(player);

        // 7. Skill 2: Vồ áp sát
        if (distance <= LUNGE_TRIGGER_DISTANCE
                && canUseLunge(now)) {

            startLungeWindup(player, now);
            return;
        }

        // 8. Skill 1: Lao tới
        if (distance >= DASH_MIN_RANGE
                && distance <= DASH_MAX_RANGE
                && canUseDash(now)) {

            startDashWindup(player, now);
            return;
        }

        // 9. Truy đuổi thông thường (có trượt né vật cản)
        state = BossState.CHASE;
        chaseSliding(player, room);
    }

    public boolean isEnraged() {
        return !isDead() && getHp() * 2 < getMaxHp();
    }

    @Override
    public boolean isWithinHitbox(Player player) {
        if (super.isWithinHitbox(player)) {
            return true;
        }
        if (player == null) {
            return false;
        }
        Rectangle bodyBounds = new Rectangle(
                (int) Math.round(getX() + 34),
                (int) Math.round(getY() + 6),
                Math.max(1, getWidth() - 68),
                Math.max(1, getHeight() - 8)
        );
        return bodyBounds.intersects(player.getHurtBounds());
    }

    @Override
    public List<CombatTelegraph> getTelegraphs() {
        if (isDead()) {
            return List.of();
        }
        if (state == BossState.DASH_WINDUP) {
            return List.of(new CombatTelegraph.Line(
                    getCenterX(),
                    getCenterY(),
                    lockedDirX,
                    lockedDirY,
                    DASH_PREVIEW_LENGTH,
                    DASH_HALF_WIDTH,
                    getWindupProgress()
            ));
        }
        if (state == BossState.LUNGE_WINDUP) {
            return List.of(new CombatTelegraph.Circle(
                    getCenterX(),
                    getCenterY(),
                    LUNGE_TELEGRAPH_RADIUS,
                    getWindupProgress(),
                    false
            ));
        }
        return List.of();
    }

    @Override
    public String getHealthBarTitle() {
        return isEnraged() ? getName() + "  [CUỒNG NỘ]" : getName();
    }

    @Override
    public boolean isHealthBarEnraged() {
        return isEnraged();
    }

    private void lockDirectionToward(Player player) {
        faceToward(player);
        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double len = Math.hypot(dx, dy);
        if (len > 0.001) {
            lockedDirX = dx / len;
            lockedDirY = dy / len;
        } else {
            lockedDirX = getFacingX() >= 0 ? 1.0 : -1.0;
            lockedDirY = 0.0;
        }
    }

    private void chaseSliding(Player player, Room room) {
        double oldX = getX();
        double oldY = getY();
        chase(player, room);
        if (Math.hypot(getX() - oldX, getY() - oldY) >= 0.4) {
            return;
        }
        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double len = Math.hypot(dx, dy);
        if (len <= 1.0) {
            return;
        }
        double dirX = dx / len;
        double dirY = dy / len;
        if (Math.abs(dirX) >= Math.abs(dirY)) {
            move(Math.signum(dirX), 0, room);
            if (Math.hypot(getX() - oldX, getY() - oldY) < 0.4) {
                move(0, dirY == 0 ? 1 : Math.signum(dirY), room);
            }
        } else {
            move(0, Math.signum(dirY), room);
            if (Math.hypot(getX() - oldX, getY() - oldY) < 0.4) {
                move(dirX == 0 ? 1 : Math.signum(dirX), 0, room);
            }
        }
    }


    // =========================
    // SKILL 1: LAO TỚI
    // =========================

    private boolean canUseDash(long now) {
        long cd = isEnraged() ? ENRAGED_DASH_COOLDOWN : DASH_COOLDOWN;
        return !hasUsedDash || now - lastDashTime >= cd;
    }

    private void startDashWindup(Player player, long now) {
        lockDirectionToward(player);
        state = BossState.DASH_WINDUP;
        stateStartTime = now;
        lastDashTime = now;
        hasUsedDash = true;
    }

    private void beginDash(long now) {
        state = BossState.DASH_STRIKE;
        stateStartTime = now;
        dashHit = false;
        SoundService.play(SoundId.BOSS_SWISH);
    }

    private void updateDash(Player player, Room room, long now) {

        if (now - stateStartTime >= DASH_DURATION) {
            enterRecover(now, DASH_RECOVER_NANOS);
            return;
        }

        // Lao theo hướng đã khóa
        double oldX = getX();
        double oldY = getY();
        move(
                lockedDirX * DASH_SPEED_MULTIPLIER,
                lockedDirY * DASH_SPEED_MULTIPLIER,
                room
        );
        if (Math.hypot(getX() - oldX, getY() - oldY) < 0.5) {
            enterRecover(now, WALL_SLAM_RECOVER_NANOS);
            return;
        }

        // Chỉ gây sát thương một lần
        if (!dashHit && isWithinHitbox(player)) {
            player.takeDamage(DASH_DAMAGE, this);
            dashHit = true;
        }
    }

    // =========================
    // SKILL 2: VỒ ÁP SÁT
    // =========================

    private boolean canUseLunge(long now) {
        long cd = isEnraged() ? ENRAGED_LUNGE_COOLDOWN : LUNGE_COOLDOWN;
        return !hasUsedLunge || now - lastLungeTime >= cd;
    }

    private void startLungeWindup(Player player, long now) {
        lockDirectionToward(player);
        state = BossState.LUNGE_WINDUP;
        stateStartTime = now;
        lastLungeTime = now;
        hasUsedLunge = true;
    }

    private void beginLunge(long now) {
        state = BossState.LUNGE_BITE;
        stateStartTime = now;
        lungeHit = false;
        SoundService.play(SoundId.BOSS1_ROAR);
        SoundService.play(SoundId.BOSS_SWISH);
    }

    private void updateLunge(Player player, Room room, long now) {

        if (now - stateStartTime >= LUNGE_DURATION) {
            enterRecover(now, LUNGE_RECOVER_NANOS);
            return;
        }

        // Vồ theo hướng đã khóa
        move(
                lockedDirX * LUNGE_SPEED_MULTIPLIER,
                lockedDirY * LUNGE_SPEED_MULTIPLIER,
                room
        );

        // Chỉ gây sát thương một lần
        if (!lungeHit && isWithinHitbox(player)) {
            player.takeDamage(LUNGE_DAMAGE, this);
            lungeHit = true;
        }
    }

    private void enterRecover(long now, long durationNanos) {
        state = BossState.RECOVER;
        stateStartTime = now;
        recoverDurationNanos = durationNanos;
    }

    // =========================
    // ANIMATION & LIFECYCLE
    // =========================

    private static final int LOOP_FRAME_DURATION_MS = 130;
    private static final int DASH_FRAME_DURATION_MS = 58;
    private static final int LUNGE_FRAME_DURATION_MS = 50;
    private static final int DEATH_FRAME_DURATION_MS = 140;

    @Override
    public String getSpriteKey() {
        return "boss1";
    }

    @Override
    public String getAnimState() {
        return switch (state) {
            case DASH_STRIKE -> "dash";
            case LUNGE_BITE -> "lunge";
            case CHASE -> "run";
            case DEATH -> "death";
            case IDLE, DASH_WINDUP, LUNGE_WINDUP, RECOVER -> "idle";
        };
    }

    @Override
    public int getAnimFrameDurationMs(String animState) {
        return switch (animState) {
            case "dash" -> DASH_FRAME_DURATION_MS;
            case "lunge" -> LUNGE_FRAME_DURATION_MS;
            case "death" -> DEATH_FRAME_DURATION_MS;
            default -> LOOP_FRAME_DURATION_MS;
        };
    }

    @Override
    public int resolveAnimFrameIndex(String animState, int frameCount) {
        if (frameCount <= 1) {
            return 0;
        }
        if ("idle".equals(animState) || "run".equals(animState)) {
            return super.resolveAnimFrameIndex(animState, frameCount);
        }
        int frameDuration = getAnimFrameDurationMs(animState);
        return (int) Math.min(getAnimationElapsedMillis() / frameDuration, frameCount - 1);
    }

    @Override
    public boolean isRemovable() {
        return isDead() && !isPlayingDeathAnimation();
    }

    @Override
    public List<Pickup> createDeathDrops(Room room) {
        int propW = 48;
        int propH = 14;
        Point spot = room != null
                ? room.findDropPosition(getCenterX(), getCenterY(), propW, propH, true)
                : new Point((int) Math.round(getCenterX() - propW / 2.0), (int) Math.round(getCenterY() - propH / 2.0));
        return List.of(new FirearmPickup(
                new RoomProp("/pickups/weapons/item_shotgun.png", spot.x, spot.y, propW, propH, false),
                new Shotgun(true)
        ));
    }

    public boolean isDashing() {
        return state == BossState.DASH_STRIKE;
    }

    public long getAnimationElapsedMillis() {
        return (System.nanoTime() - stateStartTime) / 1_000_000L;
    }

    public boolean isPlayingDeathAnimation() {
        return state == BossState.DEATH && getAnimationElapsedMillis() < DEATH_ANIMATION_DURATION_MS;
    }

    public boolean isLunging() {
        return state == BossState.LUNGE_BITE;
    }

    public boolean isDashWindup() {
        return state == BossState.DASH_WINDUP;
    }

    public boolean isLungeWindup() {
        return state == BossState.LUNGE_WINDUP;
    }

    public boolean isRecovering() {
        return state == BossState.RECOVER;
    }

    public double getWindupProgress() {
        long now = System.nanoTime();
        if (state == BossState.DASH_WINDUP) {
            long dur = isEnraged() ? ENRAGED_DASH_WINDUP_NANOS : DASH_WINDUP_NANOS;
            return Math.min(1.0, Math.max(0.0, (now - stateStartTime) / (double) dur));
        }
        if (state == BossState.LUNGE_WINDUP) {
            long dur = isEnraged() ? ENRAGED_LUNGE_WINDUP_NANOS : LUNGE_WINDUP_NANOS;
            return Math.min(1.0, Math.max(0.0, (now - stateStartTime) / (double) dur));
        }
        return 0.0;
    }

    public double getLockedDirX() {
        return lockedDirX;
    }

    public double getLockedDirY() {
        return lockedDirY;
    }

    public double getDashPreviewLength() {
        return DASH_PREVIEW_LENGTH;
    }
}
