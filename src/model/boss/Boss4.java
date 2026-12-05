package model.boss;

import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import map.Room;
import model.CombatTelegraph;
import model.player.Player;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * Floor 3 boss ("Duller"): stalks perimeter walls, dives underground to slide
 * along walls, snatches players toward cover, panic-sprints when caught in
 * flashlight beams, and recoils from Almond Water safe zones.
 */
public class Boss4 extends Boss {

    private static final String DEFAULT_NAME = "Duller";
    private static final int DEFAULT_MAX_HP = 360;
    private static final int DEFAULT_SPEED = 3;
    private static final int DEFAULT_BASE_DAMAGE = 25;
    private static final double DEFAULT_DETECTION_RANGE = 900;
    private static final double DEFAULT_HITBOX_RADIUS = 30.0;
    private static final int DEFAULT_WIDTH = 60;
    private static final int DEFAULT_HEIGHT = 90;

    public enum State {
        SHADOW_AMBUSH,
        SHADOW_SLASH,
        WALL_SNATCH,
        PANIC_SPRINT,
        IN_WALL,
        PHANTOM_LUNGE,
        EXPOSED,
        REPELLED,
        DEATH
    }

    // Các pha của chiêu 1: Wall Snatch
    private enum SnatchPhase {
        TELEGRAPH,
        EXTENDING,
        GRABBED,
        RETRACTING
    }

    private static final int DEATH_FRAME_COUNT = 4;
    private static final int DEATH_FRAME_DURATION_MS = 160;
    private static final long DEATH_FRAME_DURATION_NANOS = 160_000_000L;
    private static final long DEATH_CORPSE_HOLD_NANOS = 350_000_000L;
    private static final double PHASE2_HP_THRESHOLD = 0.55;
    private static final long MIN_SPRINT_BEFORE_DIVE_NANOS = 450_000_000L;
    private static final long MIN_WALL_HIDE_BEFORE_SNATCH_NANOS = 320_000_000L;
    private static final long WALL_HIDE_DURATION_NANOS = 950_000_000L;
    private static final long WALL_DIVE_COOLDOWN_NANOS = 5_000_000_000L;
    private static final long PANIC_COOLDOWN_NANOS = 4_800_000_000L;
    private static final int STRUGGLE_TO_ESCAPE = 8;
    private static final int GRAB_BLEED_DAMAGE = 3;
    private static final long GRAB_BLEED_INTERVAL_NANOS = 450_000_000L;
    private static final int SNATCH_HEAVY_DAMAGE = 34;
    private static final double MAX_SNATCH_RANGE = 480.0;
    private static final double SNATCH_EXTEND_STEP = 0.095;
    private static final double MAX_SNATCH_LEAD_PIXELS = 75.0;
    private static final long SNATCH_TELEGRAPH_NANOS = 340_000_000L;
    private static final long SNATCH_COOLDOWN_NANOS = 1_450_000_000L;
    private static final long ENRAGED_SNATCH_COOLDOWN_NANOS = 1_100_000_000L;
    private static final double SPRINT_MULTIPLIER = 2.4;
    private static final long SPRINT_DURATION_NANOS = 1_100_000_000L;
    private static final double WALL_SLIDE_SPEED_MULTIPLIER = 2.5;
    private static final double AMBUSH_LUNGE_RANGE = 95.0;
    private static final double FLASHLIGHT_DETECT_RANGE = 230.0;
    private static final double FLASHLIGHT_LOOK_DOT = 0.78;

    // --- Chiêu Shadow Slash (cận chiến nhanh trên mặt sàn) ---
    private static final double SLASH_TRIGGER_RANGE = 145.0;
    private static final double SLASH_RADIUS = 125.0;
    private static final long SLASH_WINDUP_NANOS = 280_000_000L;
    private static final long SLASH_COOLDOWN_NANOS = 1_900_000_000L;
    private static final int SLASH_DAMAGE = 18;

    // --- Chiêu Phantom Lunge (Mọi pha, nhanh hơn ở Phase 2) ---
    private static final long LUNGE_WINDUP_NANOS = 320_000_000L;
    private static final long LUNGE_DURATION_NANOS = 340_000_000L;
    private static final long LUNGE_COOLDOWN_PHASE1_NANOS = 2_800_000_000L;
    private static final long LUNGE_COOLDOWN_PHASE2_NANOS = 2_100_000_000L;
    private static final double LUNGE_SPEED_MULTIPLIER = 4.5;
    private static final int LUNGE_DAMAGE = 20;
    private static final long LUNGE_STUN_MS = 140L;
    private static final double LUNGE_TELEGRAPH_LENGTH = 360.0;
    private static final int LUNGE_HALF_WIDTH = 26;

    // --- Cửa sổ EXPOSED (hở sườn nhận thêm sát thương sau mỗi đòn) ---
    private static final long EXPOSED_DURATION_PHASE1_NANOS = 900_000_000L;
    private static final long EXPOSED_DURATION_PHASE2_NANOS = 680_000_000L;
    private static final double EXPOSED_DAMAGE_MULTIPLIER = 1.30;

    // --- Almond Water Diminishing Returns ---
    private static final double SAFE_ZONE_MAX_RADIUS = 155.0;
    private static final long SAFE_ZONE_MAX_DURATION_NANOS = 3_500_000_000L;
    private static final long WALL_BAN_MAX_NANOS = 4_500_000_000L;
    private static final long STUN_FIRST_NANOS = 1_100_000_000L;
    private static final long STUN_SECOND_NANOS = 500_000_000L;
    private static final long STUN_DR_WINDOW_NANOS = 10_000_000_000L;
    private static final long STUN_IMMUNE_NANOS = 6_000_000_000L;

    private boolean submergedInWall;
    private long sprintStartTime;
    private long wallEnterTime;
    private long wallHideEndTime;
    private boolean hasDoveRecently;
    private long nextWallDiveTime;
    private boolean hasPanickedRecently;
    private long nextPanicTime;
    private double wallPerimeterPos;
    private State state = State.SHADOW_AMBUSH;
    private SnatchPhase snatchPhase = SnatchPhase.EXTENDING;

    // --- Chiêu 1: Wall Snatch ---
    private double armStartX;
    private double armStartY;
    private double armEndX;
    private double armEndY;
    private double targetX;
    private double targetY;
    private double armProgress = 0.0;
    private boolean isArmActive = false;
    private boolean isGrabbingPlayer = false;
    private int struggleProgress = 0;
    private long lastGrabBleedTime;
    private boolean hasGrabBled;
    private long snatchTelegraphStartTime;
    private boolean hasSnatched;
    private long nextSnatchTime;

    // --- Chiêu 2: Panic Sprint ---
    private long sprintEndTime;
    private int turnSign = 1;

    // --- Chiêu 3: Shadow Ambush & Slash ---
    private double ambushCharge = 0.0;
    private boolean hasPrevPlayerPos;
    private double prevPlayerX;
    private double prevPlayerY;
    private double estPlayerVelX;
    private double estPlayerVelY;
    private long slashStartTime;
    private boolean hasSlashed;
    private long nextSlashTime;

    // --- Chiêu Phantom Lunge & Exposed ---
    private boolean lungeWindup;
    private long lungeStateStartTime;
    private boolean hasLunged;
    private long nextLungeTime;
    private double lungeDirX = 1.0;
    private double lungeDirY;
    private boolean lungeHit;
    private long exposedEndTime;

    // --- Chiêu 4: Almond Water Repulsion & Stun DR ---
    private double safeZoneX;
    private double safeZoneY;
    private double safeZoneRadius;
    private boolean safeZoneActive;
    private long safeZoneEndTime;
    private boolean wallBanActive;
    private long wallBanEndTime;
    private boolean repelActive;
    private long repelEndTime;
    private int recentAlmondStunCount;
    private boolean hasRecentAlmondStun;
    private long lastAlmondStunTime;
    private boolean stunImmuneActive;
    private long stunImmuneEndTime;

    public Boss4() {
        this(DEFAULT_HITBOX_RADIUS);
    }

    public Boss4(double hitboxRadius) {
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

    private static boolean isBefore(long now, long deadline, boolean active) {
        return active && now - deadline < 0L;
    }

    private static boolean isAtOrAfter(long now, long deadline, boolean active) {
        return !active || now - deadline >= 0L;
    }

    @Override
    public void stun(long durationNanos) {
        if (submergedInWall || isDead() || durationNanos <= 0) {
            return;
        }
        long now = GameClock.nanos();
        if (isBefore(now, stunImmuneEndTime, stunImmuneActive)) {
            return;
        }
        stunImmuneActive = false;

        if (!hasRecentAlmondStun || now - lastAlmondStunTime >= STUN_DR_WINDOW_NANOS) {
            recentAlmondStunCount = 0;
        }

        long effectiveDuration;
        if (recentAlmondStunCount == 0) {
            effectiveDuration = Math.min(durationNanos, STUN_FIRST_NANOS);
            recentAlmondStunCount = 1;
        } else {
            effectiveDuration = Math.min(durationNanos, STUN_SECOND_NANOS);
            recentAlmondStunCount = 2;
            stunImmuneEndTime = now + effectiveDuration + STUN_IMMUNE_NANOS;
            stunImmuneActive = true;
        }
        hasRecentAlmondStun = true;
        lastAlmondStunTime = now;
        super.stun(effectiveDuration);
    }

    public boolean isEnraged() {
        return !isDead() && getHp() <= getMaxHp() * PHASE2_HP_THRESHOLD;
    }

    public boolean isExposed() {
        return !isDead() && state == State.EXPOSED;
    }

    public boolean isStunImmune() {
        return isBefore(GameClock.nanos(), stunImmuneEndTime, stunImmuneActive);
    }

    @Override
    public String getHealthBarTitle() {
        if (isExposed() && isEnraged()) {
            return getName() + "  [CUỒNG NỘ · HỞ SƯỜN]";
        }
        if (isExposed()) {
            return getName() + "  [HỞ SƯỜN]";
        }
        return isEnraged() ? getName() + "  [CUỒNG NỘ]" : getName();
    }

    @Override
    public boolean isHealthBarEnraged() {
        return isEnraged();
    }

    @Override
    public boolean isConcealed() {
        return submergedInWall;
    }

    public void updateBoss4(Player player, Room room, long now) {
        if (player == null || player.isDead()) {
            releasePlayer(player);
            return;
        }
        if (getHp() <= 0) {
            enterDeathState();
        }
        if (state == State.DEATH) {
            releasePlayer(player);
            return;
        }
        if (isInRoomEntryGrace()) {
            return;
        }

        updatePlayerVelocityEstimate(player);

        if (isBefore(now, safeZoneEndTime, safeZoneActive)) {
            if (submergedInWall || state == State.IN_WALL) {
                releasePlayer(player);
                ejectFromWall(room);
                state = State.REPELLED;
                repelEndTime = now + 1_600_000_000L;
                repelActive = true;
            } else if (isGrabbingPlayer || (isInsideSafeZone(getCenterX(), getCenterY()) && state != State.PHANTOM_LUNGE)) {
                releasePlayer(player);
                isArmActive = false;
                state = State.REPELLED;
                if (isAtOrAfter(now, repelEndTime, repelActive)) {
                    repelEndTime = now + 1_300_000_000L;
                    repelActive = true;
                }
            }
        } else {
            safeZoneActive = false;
        }

        switch (state) {
            case REPELLED -> handleRepelled(player, room, now);
            case PANIC_SPRINT -> handlePanicSprint(player, room, now);
            case IN_WALL -> handleInWall(player, room, now);
            case WALL_SNATCH -> handleWallSnatch(player, room, now);
            case PHANTOM_LUNGE -> handlePhantomLunge(player, room, now);
            case SHADOW_SLASH -> handleShadowSlash(player, now);
            case EXPOSED -> handleExposed(now);
            case SHADOW_AMBUSH -> handleShadowAmbush(player, room, now);
            case DEATH -> {}
        }
    }

    private void updatePlayerVelocityEstimate(Player player) {
        double px = player.getCenterX();
        double py = player.getCenterY();
        if (hasPrevPlayerPos) {
            estPlayerVelX = px - prevPlayerX;
            estPlayerVelY = py - prevPlayerY;
        }
        prevPlayerX = px;
        prevPlayerY = py;
        hasPrevPlayerPos = true;
    }

    private void ejectFromWall(Room room) {
        submergedInWall = false;
        isArmActive = false;
        isGrabbingPlayer = false;

        if (room == null) {
            return;
        }

        WallPerimeterNavigator.Bounds bounds = WallPerimeterNavigator.getWalkableBounds(
                room, getX(), getY(), getWidth(), getHeight());
        double toCenterX = bounds.centerX() - getX();
        double toCenterY = bounds.centerY() - getY();
        double dist = Math.hypot(toCenterX, toCenterY);
        if (dist > 0) {
            double dirX = toCenterX / dist;
            double dirY = toCenterY / dist;
            for (int step = 0; step < 10; step++) {
                if (!tryMove(dirX * 8.0, dirY * 8.0, room)) {
                    break;
                }
            }
        }
    }

    // =========================================================
    // CHIÊU 1: WALL SNATCH (Thò tay xuyên tường tóm & kéo)
    // =========================================================

    private void handleWallSnatch(Player player, Room room, long now) {
        double playerCenterX = player.getCenterX();
        double playerCenterY = player.getCenterY();

        switch (snatchPhase) {
            case TELEGRAPH -> {
                if (now - snatchTelegraphStartTime >= SNATCH_TELEGRAPH_NANOS) {
                    snatchPhase = SnatchPhase.EXTENDING;
                    SoundService.play(SoundId.BOSS_SWISH);
                }
            }
            case EXTENDING -> {
                armProgress = Math.min(1.0, armProgress + SNATCH_EXTEND_STEP);
                armEndX = armStartX + (targetX - armStartX) * armProgress;
                armEndY = armStartY + (targetY - armStartY) * armProgress;

                double distToHand = Math.hypot(playerCenterX - armEndX, playerCenterY - armEndY);
                if (distToHand <= 32.0 && !(isBefore(now, safeZoneEndTime, safeZoneActive)
                        && isInsideSafeZone(playerCenterX, playerCenterY))) {
                    isGrabbingPlayer = true;
                    struggleProgress = 0;
                    hasGrabBled = false;
                    lastGrabBleedTime = now;
                    player.setGrabbed(true);
                    snatchPhase = SnatchPhase.GRABBED;
                    SoundService.play(SoundId.BOSS4_GRAB);
                } else if (armProgress >= 1.0) {
                    snatchPhase = SnatchPhase.RETRACTING;
                }
            }
            case GRABBED -> {
                if (!hasGrabBled || now - lastGrabBleedTime >= GRAB_BLEED_INTERVAL_NANOS) {
                    player.takeDamage(GRAB_BLEED_DAMAGE, this);
                    lastGrabBleedTime = now;
                    hasGrabBled = true;
                }
                double dx = armStartX - playerCenterX;
                double dy = armStartY - playerCenterY;
                double dist = Math.hypot(dx, dy);

                if (dist > 28.0) {
                    double pullSpeed = 2.8;
                    double stepX = (dx / dist) * pullSpeed;
                    double stepY = (dy / dist) * pullSpeed;
                    boolean moved = moveGrabbedPlayer(player, room, stepX, stepY);
                    armEndX = player.getCenterX();
                    armEndY = player.getCenterY();
                    if (moved) {
                        return;
                    }
                }
                player.takeDamage(SNATCH_HEAVY_DAMAGE, this);
                releasePlayer(player);
                snatchPhase = SnatchPhase.RETRACTING;
            }
            case RETRACTING -> {
                armProgress -= 0.08;
                if (armProgress <= 0.0) {
                    submergedInWall = false;
                    armProgress = 0.0;
                    isArmActive = false;
                    enterExposed(now);
                } else {
                    armEndX = armStartX + (armEndX - armStartX) * armProgress;
                    armEndY = armStartY + (armEndY - armStartY) * armProgress;
                }
            }
        }
    }

    private boolean moveGrabbedPlayer(Player player, Room room, double stepX, double stepY) {
        if (room == null) {
            player.setX(player.getX() + stepX);
            player.setY(player.getY() + stepY);
            return true;
        }
        boolean moved = false;
        if (Math.abs(stepX) > 1e-6) {
            double nextX = player.getX() + stepX;
            if (!room.checkCollision(player.getMovementBoundsAt(nextX, player.getY()))) {
                player.setX(nextX);
                moved = true;
            }
        }
        if (Math.abs(stepY) > 1e-6) {
            double nextY = player.getY() + stepY;
            if (!room.checkCollision(player.getMovementBoundsAt(player.getX(), nextY))) {
                player.setY(nextY);
                moved = true;
            }
        }
        return moved;
    }

    // =========================================================
    // CHIÊU 2: PANIC SPRINT (Bỏ chạy tốc độ cao & bẻ góc)
    // =========================================================

    private void handlePanicSprint(Player player, Room room, long now) {
        if (now - sprintEndTime >= 0L) {
            if (isNearWall(room) && !isBefore(now, wallBanEndTime, wallBanActive)) {
                enterWall(room, now);
            } else {
                ambushCharge = 0.0;
                state = State.SHADOW_AMBUSH;
            }
            return;
        }

        double awayX = getCenterX() - player.getCenterX();
        double awayY = getCenterY() - player.getCenterY();
        double dist = Math.hypot(awayX, awayY);
        if (dist == 0) {
            awayX = 1;
            dist = 1;
        }

        double dirX = awayX / dist;
        double dirY = awayY / dist;
        double sprintSpeed = Math.max(1.0, getSpeed()) * SPRINT_MULTIPLIER;

        boolean moved = tryMove(dirX * sprintSpeed, dirY * sprintSpeed, room);
        if (!moved) {
            if (now - sprintStartTime >= MIN_SPRINT_BEFORE_DIVE_NANOS) {
                enterWall(room, now);
                return;
            }
            double perpX = -dirY * turnSign;
            double perpY = dirX * turnSign;
            if (!tryMove(perpX * sprintSpeed, perpY * sprintSpeed, room)) {
                turnSign = -turnSign;
                if (!tryMove(-perpX * sprintSpeed, -perpY * sprintSpeed, room)) {
                    enterWall(room, now);
                }
            }
        }
    }

    private boolean canWallDive(long now) {
        return isAtOrAfter(now, nextWallDiveTime, hasDoveRecently);
    }

    private boolean canPanicSprint(long now) {
        return isAtOrAfter(now, nextPanicTime, hasPanickedRecently);
    }

    private void enterWall(Room room, long now) {
        if (isBefore(now, wallBanEndTime, wallBanActive)) {
            return;
        }
        wallBanActive = false;
        submergedInWall = true;
        isArmActive = false;
        hasDoveRecently = true;
        nextWallDiveTime = now + WALL_DIVE_COOLDOWN_NANOS;
        state = State.IN_WALL;
        wallEnterTime = now;
        wallHideEndTime = now + WALL_HIDE_DURATION_NANOS;
        SoundService.play(SoundId.BOSS4_WALL_DIVE);

        WallPerimeterNavigator.Bounds bounds = WallPerimeterNavigator.getWalkableBounds(
                room, getX(), getY(), getWidth(), getHeight());
        wallPerimeterPos = WallPerimeterNavigator.positionToPerimeter(getX(), getY(), bounds);
        double[] snapped = WallPerimeterNavigator.perimeterToPosition(wallPerimeterPos, bounds);
        setX(snapped[0]);
        setY(snapped[1]);
    }

    private void handleInWall(Player player, Room room, long now) {
        WallPerimeterNavigator.Bounds bounds = WallPerimeterNavigator.getWalkableBounds(
                room, getX(), getY(), getWidth(), getHeight());
        double perimeter = bounds.perimeter();
        if (perimeter <= 0) {
            submergedInWall = false;
            state = State.SHADOW_AMBUSH;
            return;
        }

        double targetP = WallPerimeterNavigator.positionToPerimeter(player.getX(), player.getY(), bounds);
        double diff = WallPerimeterNavigator.shortestWrappedDelta(wallPerimeterPos, targetP, perimeter);
        double slideSpeed = Math.max(1.0, getSpeed()) * WALL_SLIDE_SPEED_MULTIPLIER;
        wallPerimeterPos = WallPerimeterNavigator.advanceAlongPerimeter(
                wallPerimeterPos, diff, slideSpeed, perimeter);

        double[] pos = WallPerimeterNavigator.perimeterToPosition(wallPerimeterPos, bounds);
        setX(pos[0]);
        setY(pos[1]);

        double playerCenterX = player.getCenterX();
        double playerCenterY = player.getCenterY();
        double distToPlayer = Math.hypot(playerCenterX - getCenterX(), playerCenterY - getCenterY());

        boolean canStrike = (now - wallEnterTime) >= MIN_WALL_HIDE_BEFORE_SNATCH_NANOS;
        boolean playerProtected = isBefore(now, safeZoneEndTime, safeZoneActive)
                && isInsideSafeZone(playerCenterX, playerCenterY);

        if (canStrike && !playerProtected && distToPlayer <= MAX_SNATCH_RANGE) {
            if (isEnraged() && hasSnatched && canPhantomLunge(now)) {
                startPhantomLunge(player, now);
                return;
            }
            if (isAtOrAfter(now, nextSnatchTime, hasSnatched)
                    && (Math.abs(diff) <= 180.0 || distToPlayer <= 400.0)) {
                startWallSnatch(player, room, now);
                return;
            }
        }

        if (now - wallHideEndTime >= 0L) {
            submergedInWall = false;
            ambushCharge = 0.0;
            if (canPhantomLunge(now) && !playerProtected) {
                startPhantomLunge(player, now);
            } else {
                state = State.SHADOW_AMBUSH;
            }
        }
    }

    // =========================================================
    // CHIÊU PHANTOM LUNGE, SHADOW SLASH & EXPOSED PUNISH
    // =========================================================

    private boolean canPhantomLunge(long now) {
        return !hasLunged || now - nextLungeTime >= 0L;
    }

    private boolean canSlash(long now) {
        return isAtOrAfter(now, nextSlashTime, hasSlashed);
    }

    private void startPhantomLunge(Player player, long now) {
        submergedInWall = false;
        isArmActive = false;
        ambushCharge = 0.0;
        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double len = Math.hypot(dx, dy);
        if (len > 1e-4) {
            lungeDirX = dx / len;
            lungeDirY = dy / len;
        } else {
            lungeDirX = getFacingX() >= 0 ? 1.0 : -1.0;
            lungeDirY = 0.0;
        }
        faceToward(player);
        state = State.PHANTOM_LUNGE;
        lungeWindup = true;
        lungeHit = false;
        lungeStateStartTime = now;
        hasLunged = true;
        long cd = isEnraged() ? LUNGE_COOLDOWN_PHASE2_NANOS : LUNGE_COOLDOWN_PHASE1_NANOS;
        nextLungeTime = now + cd;
        SoundService.play(SoundId.BOSS4_ROAR);
    }

    private void handlePhantomLunge(Player player, Room room, long now) {
        if (lungeWindup) {
            if (now - lungeStateStartTime >= LUNGE_WINDUP_NANOS) {
                lungeWindup = false;
                lungeStateStartTime = now;
                SoundService.play(SoundId.BOSS_SWISH);
            }
            return;
        }

        double step = Math.max(1.0, getSpeed()) * LUNGE_SPEED_MULTIPLIER;
        boolean moved = tryMoveSliding(lungeDirX * step, lungeDirY * step, room);

        if (!lungeHit && isWithinHitbox(player)) {
            player.takeDamage(LUNGE_DAMAGE, this);
            player.applyStun(LUNGE_STUN_MS);
            lungeHit = true;
        }

        if (!moved || now - lungeStateStartTime >= LUNGE_DURATION_NANOS) {
            enterExposed(now);
        }
    }

    private void startShadowSlash(Player player, long now) {
        submergedInWall = false;
        isArmActive = false;
        ambushCharge = 0.0;
        faceToward(player);
        state = State.SHADOW_SLASH;
        slashStartTime = now;
        hasSlashed = true;
        nextSlashTime = now + SLASH_COOLDOWN_NANOS;
        SoundService.play(SoundId.BOSS_SWISH);
    }

    private void handleShadowSlash(Player player, long now) {
        if (now - slashStartTime < SLASH_WINDUP_NANOS) {
            return;
        }
        if (distanceTo(player) <= SLASH_RADIUS) {
            player.takeDamage(SLASH_DAMAGE, this);
        }
        SoundService.play(SoundId.BOSS4_GRAB);
        enterExposed(now);
    }

    private void enterExposed(long now) {
        submergedInWall = false;
        isArmActive = false;
        state = State.EXPOSED;
        long duration = isEnraged() ? EXPOSED_DURATION_PHASE2_NANOS : EXPOSED_DURATION_PHASE1_NANOS;
        exposedEndTime = now + duration;
    }

    private void handleExposed(long now) {
        if (now - exposedEndTime >= 0L) {
            state = State.SHADOW_AMBUSH;
        }
    }

    // =========================================================
    // CHIÊU 3: SHADOW AMBUSH (Chủ động áp sát & tung đòn nhanh trên sàn)
    // =========================================================

    private void handleShadowAmbush(Player player, Room room, long now) {
        double playerCenterX = player.getCenterX();
        double playerCenterY = player.getCenterY();
        double toPlayerX = playerCenterX - getCenterX();
        double toPlayerY = playerCenterY - getCenterY();
        double dist = Math.hypot(toPlayerX, toPlayerY);

        if (isNearWall(room) && dist <= AMBUSH_LUNGE_RANGE && isAtOrAfter(now, nextSnatchTime, hasSnatched)) {
            startWallSnatch(player, room, now);
            return;
        }

        boolean wallBlocked = WallPerimeterNavigator.hasWallBetween(
                getCenterX(), getCenterY(), playerCenterX, playerCenterY, room);

        if (!wallBlocked && dist <= SLASH_TRIGGER_RANGE && canSlash(now)) {
            startShadowSlash(player, now);
            return;
        }

        if (!wallBlocked && dist <= 390.0 && canPhantomLunge(now)) {
            startPhantomLunge(player, now);
            return;
        }

        if (canWallDive(now) && !isBefore(now, wallBanEndTime, wallBanActive)
                && (wallBlocked || dist > 230.0) && isNearWall(room)) {
            enterWall(room, now);
            return;
        }

        if (!wallBlocked && dist > 1e-6 && dist < FLASHLIGHT_DETECT_RANGE) {
            double toBossX = -toPlayerX / dist;
            double toBossY = -toPlayerY / dist;
            double lookX = Math.cos(player.getTargetFlashlightAngle());
            double lookY = Math.sin(player.getTargetFlashlightAngle());
            double lookDot = lookX * toBossX + lookY * toBossY;
            if (lookDot > FLASHLIGHT_LOOK_DOT && canPanicSprint(now) && !isEnraged()) {
                isArmActive = false;
                ambushCharge = 0.0;
                triggerPanicSprint(player, now);
                return;
            }
        }

        chaseAndTrack(player, room);
    }

    // =========================================================
    // CHIÊU 4: ALMOND WATER REPULSION (Co rúm & lùi khỏi vùng an toàn)
    // =========================================================

    private void handleRepelled(Player player, Room room, long now) {
        double awayX = getCenterX() - safeZoneX;
        double awayY = getCenterY() - safeZoneY;
        double dist = Math.hypot(awayX, awayY);
        if (dist == 0) {
            awayX = 1;
            dist = 1;
        }

        if (isAtOrAfter(now, repelEndTime, repelActive)
                && (isAtOrAfter(now, safeZoneEndTime, safeZoneActive) || dist > safeZoneRadius + 25.0)) {
            if (isEnraged() && canPhantomLunge(now)) {
                startPhantomLunge(player, now);
            } else if (isBefore(now, wallBanEndTime, wallBanActive)) {
                triggerPanicSprint(player, now);
            } else {
                state = State.SHADOW_AMBUSH;
            }
            return;
        }

        if (dist <= safeZoneRadius + 20.0) {
            double repelSpeed = Math.max(1.0, getSpeed()) * 1.3;
            boolean moved = tryMove((awayX / dist) * repelSpeed, (awayY / dist) * repelSpeed, room);
            if (!moved && isAtOrAfter(now, wallBanEndTime, wallBanActive)) {
                triggerPanicSprint(player, now);
            }
        }
    }

    // =========================================================
    // CÁC HÀM HỖ TRỢ DI CHUYỂN & TƯỜNG
    // =========================================================

    @Override
    public void takeDamage(int amount) {
        if (amount <= 0 || isDead() || submergedInWall) {
            return;
        }

        int effectiveDamage = state == State.EXPOSED
                ? Math.max(amount, (int) Math.round(amount * EXPOSED_DAMAGE_MULTIPLIER))
                : amount;
        super.takeDamage(effectiveDamage);
        if (getHp() <= 0) {
            enterDeathState();
            return;
        }

        long now = GameClock.nanos();
        if (state == State.SHADOW_AMBUSH && !isEnraged() && canPanicSprint(now) && canWallDive(now)) {
            triggerPanicSprint(null, now);
        }
    }

    private void enterDeathState() {
        if (state == State.DEATH) {
            return;
        }
        state = State.DEATH;
        startDeathAnimation();
        submergedInWall = false;
        isArmActive = false;
        isGrabbingPlayer = false;
        SoundService.play(SoundId.BOSS_DEATH_ROAR);
    }

    public boolean isDying() {
        return state == State.DEATH;
    }

    public int getDeathFrameIndex() {
        if (state != State.DEATH || !isDeathStarted()) {
            return 0;
        }
        return resolveDeathFrameIndex(DEATH_FRAME_COUNT, DEATH_FRAME_DURATION_MS);
    }

    @Override
    public boolean isDead() {
        return getHp() <= 0;
    }

    @Override
    public boolean isRemovable() {
        long totalNanos = DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_NANOS + DEATH_CORPSE_HOLD_NANOS;
        return isDeathAnimationFinished(totalNanos, false);
    }

    public void onAlmondWaterUsed(double x, double y, double radius, long durationNanos) {
        long now = GameClock.nanos();
        long clampedDuration = Math.min(SAFE_ZONE_MAX_DURATION_NANOS, Math.max(1_000_000_000L, durationNanos));
        this.safeZoneX = x;
        this.safeZoneY = y;
        this.safeZoneRadius = Math.min(SAFE_ZONE_MAX_RADIUS, Math.max(80.0, radius));
        this.safeZoneEndTime = now + clampedDuration;
        this.safeZoneActive = true;
        this.wallBanEndTime = now + Math.min(WALL_BAN_MAX_NANOS, clampedDuration + 1_000_000_000L);
        this.wallBanActive = true;

        if (isGrabbingPlayer || (isInsideSafeZone(getCenterX(), getCenterY()) && state != State.PHANTOM_LUNGE)) {
            isGrabbingPlayer = false;
            submergedInWall = false;
            isArmActive = false;
            this.state = State.REPELLED;
            this.repelEndTime = now + 1_500_000_000L;
            this.repelActive = true;
        }
    }

    /** Advances escape struggle when the player mashes while grabbed. */
    public void onPlayerStruggle(Player player) {
        if (!isGrabbingPlayer) {
            return;
        }
        struggleProgress++;
        if (struggleProgress >= STRUGGLE_TO_ESCAPE) {
            releasePlayer(player);
            snatchPhase = SnatchPhase.RETRACTING;
            nextSnatchTime = GameClock.nanos() + SNATCH_COOLDOWN_NANOS;
            hasSnatched = true;
            SoundService.play(SoundId.PLAYER_DASH);
        }
    }

    private void triggerPanicSprint(Player player, long now) {
        releasePlayer(player);
        submergedInWall = false;
        isArmActive = false;
        hasPanickedRecently = true;
        nextPanicTime = now + PANIC_COOLDOWN_NANOS;
        state = State.PANIC_SPRINT;
        sprintStartTime = now;
        sprintEndTime = now + SPRINT_DURATION_NANOS;
        SoundService.play(SoundId.BOSS4_ROAR);
    }

    private void releasePlayer(Player player) {
        isGrabbingPlayer = false;
        struggleProgress = 0;
        if (player != null) {
            player.setGrabbed(false);
        }
    }

    private boolean isInsideSafeZone(double x, double y) {
        return Math.hypot(x - safeZoneX, y - safeZoneY) <= safeZoneRadius;
    }

    private boolean tryMove(double dx, double dy, Room room) {
        double nextX = getX() + dx;
        double nextY = getY() + dy;
        if (canMoveTo(nextX, nextY, room)) {
            setX(nextX);
            setY(nextY);
            if (dx != 0) {
                setFacingX(dx);
            }
            return true;
        }
        return false;
    }

    private boolean canMoveTo(double nextX, double nextY, Room room) {
        if (room == null) {
            return true;
        }
        Rectangle nextBounds = new Rectangle((int) nextX, (int) nextY, getWidth(), getHeight());
        return !room.checkCollision(nextBounds);
    }

    private boolean isNearWall(Room room) {
        if (room == null) {
            return true;
        }
        int margin = 12;
        return !canMoveTo(getX() - margin, getY(), room)
                || !canMoveTo(getX() + margin, getY(), room)
                || !canMoveTo(getX(), getY() - margin, room)
                || !canMoveTo(getX(), getY() + margin, room);
    }

    private boolean tryMoveSliding(double dx, double dy, Room room) {
        boolean moved = false;
        if (Math.abs(dx) > 1e-6 && tryMove(dx, 0, room)) {
            moved = true;
        }
        if (Math.abs(dy) > 1e-6 && tryMove(0, dy, room)) {
            moved = true;
        }
        return moved;
    }

    private void moveTowardNearestWall(Room room) {
        double speed = Math.max(1.0, getSpeed());
        WallPerimeterNavigator.CardinalDir dir = WallPerimeterNavigator.findNearestWallDirection(
                getX(), getY(), getWidth(), getHeight(), room);
        if (!tryMove(dir.dx() * speed, dir.dy() * speed, room)) {
            tryMove(dir.dy() * speed, dir.dx() * speed, room);
        }
    }

    private void startWallSnatch(Player player, Room room, long now) {
        state = State.WALL_SNATCH;
        snatchPhase = SnatchPhase.TELEGRAPH;
        snatchTelegraphStartTime = now;
        long snatchCd = isEnraged() ? ENRAGED_SNATCH_COOLDOWN_NANOS : SNATCH_COOLDOWN_NANOS;
        nextSnatchTime = now + snatchCd;
        hasSnatched = true;
        isArmActive = true;
        armProgress = 0.0;

        double startX = getCenterX();
        double startY = getCenterY();
        double leadX = Math.max(-MAX_SNATCH_LEAD_PIXELS, Math.min(MAX_SNATCH_LEAD_PIXELS, estPlayerVelX * 5.0));
        double leadY = Math.max(-MAX_SNATCH_LEAD_PIXELS, Math.min(MAX_SNATCH_LEAD_PIXELS, estPlayerVelY * 5.0));
        targetX = player.getCenterX() + leadX;
        targetY = player.getCenterY() + leadY;
        if (room != null) {
            double minX = (room.getPadX() + 1) * Room.TILE_SIZE;
            double maxX = (room.getWidth() - room.getPadX() - 1) * Room.TILE_SIZE;
            double minY = (room.getPadY() + 1) * Room.TILE_SIZE;
            double maxY = (room.getHeight() - room.getPadY() - 1) * Room.TILE_SIZE;
            targetX = Math.max(minX, Math.min(maxX, targetX));
            targetY = Math.max(minY, Math.min(maxY, targetY));
        }

        if (!submergedInWall && room != null) {
            double[] emerged = WallPerimeterNavigator.findWallEmergencePoint(
                    startX, startY, targetX, targetY, room);
            armStartX = emerged[0];
            armStartY = emerged[1];
        } else {
            armStartX = startX;
            armStartY = startY;
        }

        armEndX = armStartX;
        armEndY = armStartY;
        faceToward(player);
    }

    public boolean isSnatchTelegraphing() {
        return state == State.WALL_SNATCH && snatchPhase == SnatchPhase.TELEGRAPH;
    }

    public double getSnatchTelegraphProgress() {
        if (!isSnatchTelegraphing()) {
            return 0.0;
        }
        return Math.min(1.0, Math.max(0.0,
                (GameClock.nanos() - snatchTelegraphStartTime) / (double) SNATCH_TELEGRAPH_NANOS));
    }

    @Override
    public List<CombatTelegraph> getTelegraphs() {
        List<CombatTelegraph> telegraphs = new ArrayList<>(3);
        if (isSnatchTelegraphing()) {
            telegraphs.add(new CombatTelegraph.Tether(
                    armStartX, armStartY, targetX, targetY, getSnatchTelegraphProgress()));
        }
        if (state == State.PHANTOM_LUNGE && lungeWindup) {
            double progress = Math.min(1.0, Math.max(0.0,
                    (GameClock.nanos() - lungeStateStartTime) / (double) LUNGE_WINDUP_NANOS));
            telegraphs.add(new CombatTelegraph.Line(
                    getCenterX(), getCenterY(), lungeDirX, lungeDirY,
                    LUNGE_TELEGRAPH_LENGTH, LUNGE_HALF_WIDTH, progress));
        }
        if (state == State.SHADOW_SLASH) {
            double progress = Math.min(1.0, Math.max(0.0,
                    (GameClock.nanos() - slashStartTime) / (double) SLASH_WINDUP_NANOS));
            telegraphs.add(new CombatTelegraph.Circle(
                    getCenterX(), getCenterY(), SLASH_RADIUS, progress, false));
        }
        if (isGrabbingPlayer) {
            telegraphs.add(new CombatTelegraph.GrabStruggle(struggleProgress, STRUGGLE_TO_ESCAPE));
        }
        return telegraphs;
    }

    public int getStruggleProgress() {
        return struggleProgress;
    }

    public int getStruggleRequired() {
        return STRUGGLE_TO_ESCAPE;
    }

    public boolean isGrabbingPlayer() {
        return isGrabbingPlayer;
    }

    @Override
    public void onRoomEntered() {
        super.onRoomEntered();
        if (!isDead()) {
            SoundService.play(SoundId.BOSS4_ROAR);
        }
    }

    @Override
    public String getSpriteKey() {
        return "boss4";
    }

    @Override
    public String getAnimState() {
        return switch (state) {
            case PANIC_SPRINT -> "walk";
            case PHANTOM_LUNGE -> lungeWindup ? "attack" : "walk";
            case SHADOW_SLASH, WALL_SNATCH -> "attack";
            case EXPOSED, REPELLED -> "hurt";
            case DEATH -> "death";
            case SHADOW_AMBUSH, IN_WALL -> "idle";
        };
    }

    @Override
    public int resolveAnimFrameIndex(String animState, int frameCount) {
        if (frameCount <= 1) {
            return 0;
        }
        if (state == State.DEATH) {
            return Math.min(getDeathFrameIndex(), frameCount - 1);
        }
        return super.resolveAnimFrameIndex(animState, frameCount);
    }

    @Override
    public void updateBehavior(Player player, Room room) {
        updateBoss4(player, room, GameClock.nanos());

        if (!isGrabbingPlayer && player != null && player.isGrabbed()) {
            player.setGrabbed(false);
        }
    }

    public boolean isSubmergedInWall() {
        return submergedInWall;
    }

    public boolean isArmActive() {
        return isArmActive;
    }

    public double getArmStartX() {
        return armStartX;
    }

    public double getArmStartY() {
        return armStartY;
    }

    public double getArmEndX() {
        return armEndX;
    }

    public double getArmEndY() {
        return armEndY;
    }

    public boolean isSafeZoneActive() {
        return isBefore(GameClock.nanos(), safeZoneEndTime, safeZoneActive);
    }

    public double getSafeZoneX() {
        return safeZoneX;
    }

    public double getSafeZoneY() {
        return safeZoneY;
    }

    public double getSafeZoneRadius() {
        return safeZoneRadius;
    }
}
