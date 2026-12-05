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
    private static final int DEFAULT_MAX_HP = 300;
    private static final int DEFAULT_SPEED = 3;
    private static final int DEFAULT_BASE_DAMAGE = 25;
    private static final double DEFAULT_DETECTION_RANGE = 900;
    private static final double DEFAULT_HITBOX_RADIUS = 28.0;
    private static final int DEFAULT_WIDTH = 60;
    private static final int DEFAULT_HEIGHT = 90;

    public enum State {
        SHADOW_AMBUSH,
        WALL_SNATCH,
        PANIC_SPRINT,
        IN_WALL,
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
    private static final long MIN_SPRINT_BEFORE_DIVE_NANOS = 550_000_000L;
    private static final long MIN_WALL_HIDE_BEFORE_SNATCH_NANOS = 900_000_000L;
    private static final long WALL_HIDE_DURATION_NANOS = 3_000_000_000L;
    private static final int STRUGGLE_TO_ESCAPE = 6;
    private static final int SNATCH_HEAVY_DAMAGE = 45;
    private static final long SNATCH_TELEGRAPH_NANOS = 380_000_000L;
    private static final long SNATCH_COOLDOWN_NANOS = 1_800_000_000L;
    private static final double SPRINT_MULTIPLIER = 2.4;
    private static final long SPRINT_DURATION_NANOS = 3_000_000_000L;
    private static final double AMBUSH_DETECT_RANGE = 240.0;
    private static final double AMBUSH_LUNGE_RANGE = 95.0;
    private static final long WALL_BAN_MIN_NANOS = 6_000_000_000L;

    private boolean submergedInWall;
    private long sprintStartTime;
    private long wallEnterTime;
    private long wallHideEndTime;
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
    private long snatchTelegraphStartTime;
    private boolean hasSnatched;
    private long nextSnatchTime;

    // --- Chiêu 2: Panic Sprint ---
    private long sprintEndTime;
    private int turnSign = 1;

    // --- Chiêu 3: Shadow Ambush ---
    private double ambushCharge = 0.0;

    // --- Chiêu 4: Almond Water Repulsion ---
    private double safeZoneX;
    private double safeZoneY;
    private double safeZoneRadius;
    private boolean safeZoneActive;
    private long safeZoneEndTime;
    private boolean wallBanActive;
    private long wallBanEndTime;
    private boolean repelActive;
    private long repelEndTime;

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
        if (!submergedInWall) {
            super.stun(durationNanos);
        }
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

        if (isBefore(now, safeZoneEndTime, safeZoneActive)) {
            if (submergedInWall || state == State.IN_WALL) {
                releasePlayer(player);
                ejectFromWall(room);
                state = State.REPELLED;
                repelEndTime = now + 2_000_000_000L;
                repelActive = true;
            } else if (isGrabbingPlayer || isInsideSafeZone(getCenterX(), getCenterY())) {
                releasePlayer(player);
                isArmActive = false;
                state = State.REPELLED;
                if (isAtOrAfter(now, repelEndTime, repelActive)) {
                    repelEndTime = now + 1_500_000_000L;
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
            case SHADOW_AMBUSH -> handleShadowAmbush(player, room, now);
            case DEATH -> {}
        }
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
                armProgress = Math.min(1.0, armProgress + 0.06);
                armEndX = armStartX + (targetX - armStartX) * armProgress;
                armEndY = armStartY + (targetY - armStartY) * armProgress;

                double distToHand = Math.hypot(playerCenterX - armEndX, playerCenterY - armEndY);
                if (distToHand <= 32.0 && !(isBefore(now, safeZoneEndTime, safeZoneActive)
                        && isInsideSafeZone(playerCenterX, playerCenterY))) {
                    isGrabbingPlayer = true;
                    struggleProgress = 0;
                    player.setGrabbed(true);
                    snatchPhase = SnatchPhase.GRABBED;
                    SoundService.play(SoundId.BOSS4_GRAB);
                } else if (armProgress >= 1.0) {
                    snatchPhase = SnatchPhase.RETRACTING;
                }
            }
            case GRABBED -> {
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
                    if (Math.hypot(playerCenterX - getCenterX(), playerCenterY - getCenterY()) < 130.0) {
                        triggerPanicSprint(player, now);
                    } else {
                        state = State.SHADOW_AMBUSH;
                    }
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
            if (isNearWall(room)) {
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

    private void enterWall(Room room, long now) {
        if (isBefore(now, wallBanEndTime, wallBanActive)) {
            return;
        }
        wallBanActive = false;
        submergedInWall = true;
        isArmActive = false;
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
        double slideSpeed = Math.max(1.0, getSpeed()) * 1.8;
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

        if (canStrike && isAtOrAfter(now, nextSnatchTime, hasSnatched)
                && Math.abs(diff) <= 30.0 && distToPlayer <= 190.0 && !playerProtected) {
            startWallSnatch(player, room);
            return;
        }

        if (now - wallHideEndTime >= 0L) {
            submergedInWall = false;
            ambushCharge = 0.0;
            state = State.SHADOW_AMBUSH;
        }
    }

    // =========================================================
    // CHIÊU 3: SHADOW AMBUSH (Rình sát tường, bị phát hiện thì chạy)
    // =========================================================

    private void handleShadowAmbush(Player player, Room room, long now) {
        double playerCenterX = player.getCenterX();
        double playerCenterY = player.getCenterY();
        double toPlayerX = playerCenterX - getCenterX();
        double toPlayerY = playerCenterY - getCenterY();
        double dist = Math.hypot(toPlayerX, toPlayerY);

        if (!isNearWall(room)) {
            ambushCharge = 0.0;
            isArmActive = false;
            moveTowardNearestWall(room);
            return;
        }

        if (dist > AMBUSH_DETECT_RANGE) {
            ambushCharge = 0.0;
            isArmActive = false;
            return;
        }

        if (WallPerimeterNavigator.hasWallBetween(getCenterX(), getCenterY(), playerCenterX, playerCenterY, room)) {
            if (dist <= 180.0 && isAtOrAfter(now, nextSnatchTime, hasSnatched)) {
                startWallSnatch(player, room);
            }
            return;
        }

        if (dist <= 1e-6) {
            return;
        }

        faceToward(player);
        ambushCharge = Math.min(1.0, ambushCharge + 0.025);
        isArmActive = true;
        armStartX = getCenterX();
        armStartY = getCenterY();
        armEndX = armStartX + (toPlayerX / dist) * (65.0 * ambushCharge);
        armEndY = armStartY + (toPlayerY / dist) * (65.0 * ambushCharge);

        double toBossX = -toPlayerX / dist;
        double toBossY = -toPlayerY / dist;
        double lookX = Math.cos(player.getTargetFlashlightAngle());
        double lookY = Math.sin(player.getTargetFlashlightAngle());
        double lookDot = lookX * toBossX + lookY * toBossY;

        if (lookDot > 0.75 && dist < 170.0) {
            isArmActive = false;
            ambushCharge = 0.0;
            triggerPanicSprint(player, now);
            return;
        }

        if ((dist <= AMBUSH_LUNGE_RANGE || ambushCharge >= 1.0)
                && isAtOrAfter(now, nextSnatchTime, hasSnatched)) {
            startWallSnatch(player, room);
        }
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
                && (isAtOrAfter(now, safeZoneEndTime, safeZoneActive) || dist > safeZoneRadius + 45.0)) {
            if (isBefore(now, wallBanEndTime, wallBanActive)) {
                triggerPanicSprint(player, now);
            } else {
                state = State.SHADOW_AMBUSH;
            }
            return;
        }

        if (dist <= safeZoneRadius + 20.0) {
            double repelSpeed = Math.max(1.0, getSpeed()) * 1.2;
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

        super.takeDamage(amount);
        if (getHp() <= 0) {
            enterDeathState();
            return;
        }

        if (state == State.SHADOW_AMBUSH) {
            long now = GameClock.nanos();
            state = State.PANIC_SPRINT;
            sprintStartTime = now;
            sprintEndTime = now + SPRINT_DURATION_NANOS;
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
        this.safeZoneX = x;
        this.safeZoneY = y;
        this.safeZoneRadius = radius;
        this.safeZoneEndTime = now + durationNanos;
        this.safeZoneActive = true;
        this.wallBanEndTime = now + Math.max(durationNanos, WALL_BAN_MIN_NANOS);
        this.wallBanActive = true;

        if (isGrabbingPlayer || isInsideSafeZone(getCenterX(), getCenterY())) {
            isGrabbingPlayer = false;
            submergedInWall = false;
            isArmActive = false;
            this.state = State.REPELLED;
            this.repelEndTime = now + 2_000_000_000L;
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

    private void moveTowardNearestWall(Room room) {
        double speed = Math.max(1.0, getSpeed());
        WallPerimeterNavigator.CardinalDir dir = WallPerimeterNavigator.findNearestWallDirection(
                getX(), getY(), getWidth(), getHeight(), room);
        if (!tryMove(dir.dx() * speed, dir.dy() * speed, room)) {
            tryMove(dir.dy() * speed, dir.dx() * speed, room);
        }
    }

    private void startWallSnatch(Player player, Room room) {
        long now = GameClock.nanos();
        state = State.WALL_SNATCH;
        snatchPhase = SnatchPhase.TELEGRAPH;
        snatchTelegraphStartTime = now;
        nextSnatchTime = now + SNATCH_COOLDOWN_NANOS;
        hasSnatched = true;
        isArmActive = true;
        armProgress = 0.0;

        double startX = getCenterX();
        double startY = getCenterY();
        targetX = player.getCenterX();
        targetY = player.getCenterY();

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
        List<CombatTelegraph> telegraphs = new ArrayList<>(2);
        if (isSnatchTelegraphing()) {
            telegraphs.add(new CombatTelegraph.Tether(
                    armStartX, armStartY, targetX, targetY, getSnatchTelegraphProgress()));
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
            case WALL_SNATCH -> "attack";
            case REPELLED -> "hurt";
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
