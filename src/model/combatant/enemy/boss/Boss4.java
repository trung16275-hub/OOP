package model.combatant.enemy.boss;

import audio.SoundId;
import audio.SoundService;
import map.Direction;
import map.Room;
import map.TileType;
import model.combatant.player.Player;

import java.awt.*;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

public class Boss4 extends Boss {

    private static final String DEFAULT_NAME = "Duller";
    private static final int DEFAULT_MAX_HP = 300;
    private static final int DEFAULT_SPEED = 3;
    private static final int DEFAULT_BASE_DAMAGE = 25;
    private static final double DEFAULT_DETECTION_RANGE = 900;
    private static final double DEFAULT_HITBOX_RADIUS = 28.0;
    private static final int DEFAULT_WIDTH = 60;
    private static final int DEFAULT_HEIGHT = 90;
    private static final int DETOUR_STEP = Room.TILE_SIZE / 4;
    private boolean blackoutPursuit;
    private boolean blackoutMoving;
    private final ArrayDeque<Point> blackoutRoute = new ArrayDeque<>();
    private double blackoutTargetX;
    private double blackoutTargetY;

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
        TELEGRAPH,  // Cảnh báo vết nứt trước khi thò tay
        EXTENDING,  // Thò tay xuyên tường vươn tới Player
        GRABBED,    // Đã chộp được và đang kéo về tường
        RETRACTING  // Thu tay lại
    }
    private static final int DEATH_FRAME_COUNT = 4;
private static final long DEATH_FRAME_DURATION_NANOS = 160_000_000L;
private static final long DEATH_CORPSE_HOLD_NANOS = 350_000_000L;
private long deathStartTime = 0L;
    private boolean submergedInWall = false;
private long sprintStartTime = 0L;
private long wallEnterTime = 0L;
private long wallHideEndTime = 0L;
private static final long MIN_SPRINT_BEFORE_DIVE_NANOS = 550_000_000L; // Chạy lộ diện ít nhất 0.55s rồi mới lặn
private static final long MIN_WALL_HIDE_BEFORE_SNATCH_NANOS = 900_000_000L; // Trượt ngầm ít nhất 0.9s để Player kịp thấy dấu vết
private static final long WALL_HIDE_DURATION_NANOS = 3_000_000_000L; // Tối đa 3 giây trong tường
private double wallPerimeterPos = 0.0;
    private State state = State.SHADOW_AMBUSH;
    private SnatchPhase snatchPhase = SnatchPhase.EXTENDING;

    // --- Chiêu 1: Wall Snatch ---
    private double armStartX, armStartY; // Điểm cánh tay nhô ra từ tường
    private double armEndX, armEndY;     // Vị trí bàn tay hiện tại
    private double targetX, targetY;     // Điểm nhắm tới lúc vươn tay
    private double armProgress = 0.0;    // 0.0 -> 1.0
    private boolean isArmActive = false;
    private boolean isGrabbingPlayer = false;
    private int struggleProgress = 0;
    private static final int STRUGGLE_TO_ESCAPE = 3;
    private static final int SNATCH_HEAVY_DAMAGE = 45;
    private static final double SNATCH_EXTENSION_STEP = 0.14;
    private static final double SNATCH_PULL_SPEED = 1.4;
    private static final long SNATCH_TELEGRAPH_NANOS = 380_000_000L;
    private static final long SNATCH_COOLDOWN_NANOS = 1_800_000_000L;
    private long snatchTelegraphStartTime = 0L;
    private long nextSnatchTime = 0L;

    // --- Chiêu 2: Panic Sprint ---
    private static final double SPRINT_MULTIPLIER = 2.4;
    private static final long SPRINT_DURATION_NANOS = 3_000_000_000L; // 3 giây
    private long sprintEndTime = 0L;
    private int turnSign = 1; // Hướng bẻ góc (1: rẽ trái, -1: rẽ phải)

    // --- Chiêu 3: Shadow Ambush ---
    private static final double AMBUSH_DETECT_RANGE = 240.0;
    private static final double AMBUSH_LUNGE_RANGE = 95.0;
    private double ambushCharge = 0.0;

    // --- Chiêu 4: Almond Water Repulsion ---
    private double safeZoneX, safeZoneY, safeZoneRadius;
    private long safeZoneEndTime = 0L;
    private boolean pendingWallExpel = false;
    private long wallBanEndTime = 0L;
    private long repelEndTime = 0L;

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

    public void updateBoss4(Player player, Room room, long now) {
    if (player == null) return;
    blackoutMoving = false;

    if (state == State.DEATH) {
        releasePlayer(player);
        return;
    }

    // Ép Boss 4 bật ra khỏi tường vào giữa phòng ngay khi dùng Almond Water
    if (pendingWallExpel) {
        pendingWallExpel = false;
        releasePlayer(player);
        ejectFromWall(room);
        state = State.REPELLED;
    }

    // Trong suốt thời gian vùng an toàn còn hiệu lực: chặn chui tường & đẩy lùi nếu lại gần
    if (now < safeZoneEndTime) {
        if (submergedInWall || state == State.IN_WALL) {
            releasePlayer(player);
            ejectFromWall(room);
            state = State.REPELLED;
            repelEndTime = now + 2_000_000_000L;
        } else if (isGrabbingPlayer || isInsideSafeZone(getCenterX(), getCenterY())) {
            releasePlayer(player);
            isArmActive = false;
            state = State.REPELLED;
            if (repelEndTime < now) {
                repelEndTime = now + 1_500_000_000L;
            }
        }
    }

    if (blackoutPursuit && state == State.IN_WALL) {
        submergedInWall = false;
        isArmActive = false;
        state = State.SHADOW_AMBUSH;
    }

    switch (state) {
        case REPELLED:
            handleRepelled(player, room, now);
            break;
        case PANIC_SPRINT:
            handlePanicSprint(player, room, now);
            break;
        case IN_WALL:
            handleInWall(player, room, now);
            break;
        case WALL_SNATCH:
            handleWallSnatch(player, room, now);
            break;
        case SHADOW_AMBUSH:
            if (blackoutPursuit) {
                pursueDuringBlackout(player, room, now);
            } else {
                handleShadowAmbush(player, room, now);
            }
            break;
        case DEATH:
            break;
    }
}

    public void setBlackoutPursuit(boolean enabled) {
        if (blackoutPursuit != enabled) {
            blackoutPursuit = enabled;
            blackoutMoving = false;
            blackoutRoute.clear();
            ambushCharge = 0.0;
            if (state == State.SHADOW_AMBUSH) {
                isArmActive = false;
            }
        }
    }

    private void pursueDuringBlackout(Player player, Room room, long now) {
        double x = player.getCenterX();
        double y = player.getCenterY();
        if (Math.hypot(x - getCenterX(), y - getCenterY()) <= AMBUSH_LUNGE_RANGE
                && !hasWallBetween(getCenterX(), getCenterY(), x, y, room)) {
            blackoutRoute.clear();
            faceToward(player);
            if (now >= nextSnatchTime) {
                startWallSnatch(player, room);
            }
            return;
        }

        if (Math.hypot(x - blackoutTargetX, y - blackoutTargetY) >= Room.TILE_SIZE) {
            blackoutRoute.clear();
        }
        Point waypoint = blackoutRoute.peekFirst();
        if (waypoint != null && Math.hypot(waypoint.x - getX(), waypoint.y - getY()) < 0.5) {
            blackoutRoute.removeFirst();
        }
        if (blackoutRoute.isEmpty()) {
            blackoutMoving = stepToward(x - getWidth() / 2.0, y - getHeight() / 2.0, room);
            if (blackoutMoving || room == null) return;
            buildBlackoutDetour(room, x, y);
        }
        waypoint = blackoutRoute.peekFirst();
        if (waypoint != null) {
            blackoutMoving = stepToward(waypoint.x, waypoint.y, room);
            if (!blackoutMoving) blackoutRoute.clear();
        }
    }

    private boolean stepToward(double targetX, double targetY, Room room) {
        double dx = targetX - getX();
        double dy = targetY - getY();
        double distance = Math.hypot(dx, dy);
        if (distance < 0.5) return false;
        double scale = Math.min(1.0, getSpeed() / distance);
        return tryMove(dx * scale, dy * scale, room);
    }

    private void buildBlackoutDetour(Room room, double targetX, double targetY) {
        blackoutTargetX = targetX;
        blackoutTargetY = targetY;
        Point start = new Point((int) getX(), (int) getY());
        ArrayDeque<Point> queue = new ArrayDeque<>();
        Map<Point, Point> parents = new HashMap<>();
        queue.add(start);
        parents.put(start, null);

        while (!queue.isEmpty()) {
            Point current = queue.remove();
            for (Direction dir : Direction.values()) {
                Point next = new Point(current.x + dir.getDx() * DETOUR_STEP,
                        current.y + dir.getDy() * DETOUR_STEP);
                if (parents.containsKey(next) || next.x < 0 || next.y < 0
                        || next.x + getWidth() > room.getWidth() * Room.TILE_SIZE
                        || next.y + getHeight() > room.getHeight() * Room.TILE_SIZE
                        || !canMoveTo(next.x, next.y, room)) {
                    continue;
                }
                parents.put(next, current);
                double centerX = next.x + getWidth() / 2.0;
                double centerY = next.y + getHeight() / 2.0;
                if (Math.hypot(targetX - centerX, targetY - centerY) <= AMBUSH_LUNGE_RANGE
                        && !hasWallBetween(centerX, centerY, targetX, targetY, room)) {
                    for (Point step = next; !step.equals(start); step = parents.get(step)) {
                        blackoutRoute.addFirst(step);
                    }
                    return;
                }
                queue.add(next);
            }
        }
    }

private void ejectFromWall(Room room) {
    submergedInWall = false;
    isArmActive = false;
    isGrabbingPlayer = false;

    if (room == null) return;

    double[] bounds = getWalkableBounds(room);
    double roomCenterX = (bounds[0] + bounds[1]) / 2.0;
    double roomCenterY = (bounds[2] + bounds[3]) / 2.0;

    double toCenterX = roomCenterX - getX();
    double toCenterY = roomCenterY - getY();
    double dist = Math.hypot(toCenterX, toCenterY);
    if (dist > 0) {
        double dirX = toCenterX / dist;
        double dirY = toCenterY / dist;
        // Đẩy Boss 4 vào trong sàn phòng tối đa 80px để thoát hẳn khỏi tường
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

    /**
     * @param player
     * @param room
     * @param now
     */
    private void handleWallSnatch(Player player, Room room, long now) {
        double playerCenterX = player.getX() + player.getWidth() / 2.0;
        double playerCenterY = player.getY() + player.getHeight() / 2.0;

        switch (snatchPhase) {
            case TELEGRAPH:
                if (now - snatchTelegraphStartTime >= SNATCH_TELEGRAPH_NANOS) {
                    snatchPhase = SnatchPhase.EXTENDING;
                    SoundService.play(SoundId.BOSS_SWISH);
                }
                break;

            case EXTENDING:
                armProgress = Math.min(1.0, armProgress + SNATCH_EXTENSION_STEP);
                targetX = playerCenterX;
                targetY = playerCenterY;
                armEndX = armStartX + (targetX - armStartX) * armProgress;
                armEndY = armStartY + (targetY - armStartY) * armProgress;
                if (armProgress >= 1.0) {
                    if (now < safeZoneEndTime && isInsideSafeZone(playerCenterX, playerCenterY)) {
                        snatchPhase = SnatchPhase.RETRACTING;
                    } else {
                        isGrabbingPlayer = true;
                        struggleProgress = 0;
                        player.setGrabbed(true);
                        snatchPhase = SnatchPhase.GRABBED;
                        SoundService.play(SoundId.BOSS4_GRAB);
                    }
                }
                break;

            case GRABBED:
                updateGrab(player, room);
                break;

            case RETRACTING:
                armProgress -= 0.08;
                if (armProgress <= 0.0) {
                    submergedInWall = false;
                    armProgress = 0.0;
                    isArmActive = false;
                    // Nếu Player đứng quá gần sau khi thu tay thì bỏ chạy
                    if (Math.hypot(playerCenterX - getCenterX(), playerCenterY - getCenterY()) < 130.0) {
                        triggerPanicSprint(player, now);
                    } else {
                        state = State.SHADOW_AMBUSH;
                    }
                } else {
                    armEndX = armStartX + (armEndX - armStartX) * armProgress;
                    armEndY = armStartY + (armEndY - armStartY) * armProgress;
                }
                break;
        }
    }

    private void updateGrab(Player player, Room room) {
        if (!isWithinHitbox(player)) {
            double dx = getCenterX() - player.getCenterX();
            double dy = getCenterY() - player.getCenterY();
            double distance = Math.hypot(dx, dy);
            if (distance > 0 && player.getSpeed() > 0 && room != null) {
                double step = Math.min(SNATCH_PULL_SPEED, distance) / (distance * player.getSpeed());
                player.move(dx * step, dy * step, room);
            }
        }
        armEndX = player.getCenterX();
        armEndY = player.getCenterY();
        if (isWithinHitbox(player)) {
            player.takeDamage(SNATCH_HEAVY_DAMAGE, this);
            releasePlayer(player);
            snatchPhase = SnatchPhase.RETRACTING;
        }
    }

    // =========================================================
    // CHIÊU 2: PANIC SPRINT (Bỏ chạy tốc độ cao & bẻ góc)
    // =========================================================
    private void handlePanicSprint(Player player, Room room, long now) {
    if (now >= sprintEndTime) {
        if (isNearWall(room)) {
            enterWall(room, now);
        } else {
            ambushCharge = 0.0;
            state = State.SHADOW_AMBUSH;
        }
        return;
    }

    double awayX = getCenterX() - (player.getX() + player.getWidth() / 2.0);
    double awayY = getCenterY() - (player.getY() + player.getHeight() / 2.0);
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
        // Đã chạy đủ lâu rồi đụng tường -> lặn thẳng vào trong tường
        if (now - sprintStartTime >= MIN_SPRINT_BEFORE_DIVE_NANOS) {
            enterWall(room, now);
            return;
        }

        // Chưa đủ thời gian chạy -> bẻ góc 90 độ trượt dọc tường
        double perpX = -dirY * turnSign;
        double perpY = dirX * turnSign;
        if (!tryMove(perpX * sprintSpeed, perpY * sprintSpeed, room)) {
            turnSign = -turnSign;
            if (!tryMove(-perpX * sprintSpeed, -perpY * sprintSpeed, room)) {
                // Bị dồn kẹt góc hoàn toàn -> lặn tường thoát thân ngay
                enterWall(room, now);
            }
        }
    }
}
private void enterWall(Room room, long now) {
    // Đang chịu khắc chế của Almond Water -> cấm chui vào tường
    if (now < wallBanEndTime) {
        return;
    }
    submergedInWall = true;
    isArmActive = false;
    state = State.IN_WALL;
    wallEnterTime = now;
    wallHideEndTime = now + WALL_HIDE_DURATION_NANOS;
    SoundService.play(SoundId.BOSS4_WALL_DIVE);

    double[] bounds = getWalkableBounds(room);
    wallPerimeterPos = posToPerimeter(getX(), getY(), bounds);
    double[] snapped = perimeterToPos(wallPerimeterPos, bounds);
    setX(snapped[0]);
    setY(snapped[1]);
}
private void handleInWall(Player player, Room room, long now) {
    double[] bounds = getWalkableBounds(room);
    double boxW = bounds[1] - bounds[0];
    double boxH = bounds[3] - bounds[2];
    double perimeter = 2.0 * (boxW + boxH);
    if (perimeter <= 0) {
        submergedInWall = false;
        state = State.SHADOW_AMBUSH;
        return;
    }

    // Tìm điểm trên mép tường gần Player nhất để trượt ngầm tới đó
    double playerTargetX = player.getX();
    double playerTargetY = player.getY();
    double targetP = posToPerimeter(playerTargetX, playerTargetY, bounds);

    // Tính đường trượt ngắn nhất dọc theo chu vi 4 bức tường
    double diff = targetP - wallPerimeterPos;
    if (diff > perimeter / 2.0) diff -= perimeter;
    if (diff < -perimeter / 2.0) diff += perimeter;

    double slideSpeed = Math.max(1.0, getSpeed()) * 1.8;
    double step = Math.signum(diff) * Math.min(Math.abs(diff), slideSpeed);
    wallPerimeterPos = ((wallPerimeterPos + step) % perimeter + perimeter) % perimeter;

    double[] pos = perimeterToPos(wallPerimeterPos, bounds);
    setX(pos[0]);
    setY(pos[1]);

    double playerCenterX = player.getX() + player.getWidth() / 2.0;
    double playerCenterY = player.getY() + player.getHeight() / 2.0;
    double distToPlayer = Math.hypot(playerCenterX - getCenterX(), playerCenterY - getCenterY());

    // Đủ thời gian trượt ngầm & Player đứng gần tường -> thò tay Wall Snatch ngay từ trong tường
    boolean canStrike = (now - wallEnterTime) >= MIN_WALL_HIDE_BEFORE_SNATCH_NANOS;
    boolean playerProtected = (now < safeZoneEndTime) && isInsideSafeZone(playerCenterX, playerCenterY);

    if (canStrike && now >= nextSnatchTime && Math.abs(diff) <= 30.0 && distToPlayer <= 190.0 && !playerProtected) {
        startWallSnatch(player, room);
        return;
    }

    // Hết thời gian trốn (Player né tốt ở giữa phòng) -> chui ra khỏi tường
    if (now >= wallHideEndTime) {
        submergedInWall = false;
        ambushCharge = 0.0;
        state = State.SHADOW_AMBUSH;
    }
}
    // =========================================================
    // CHIÊU 3: SHADOW AMBUSH (Rình sát tường, bị phát hiện thì chạy)
    // =========================================================
    private void handleShadowAmbush(Player player, Room room, long now) {
    double playerCenterX = player.getX() + player.getWidth() / 2.0;
    double playerCenterY = player.getY() + player.getHeight() / 2.0;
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

    // Tình huống 1: Player ở phía bên kia bức tường -> thò tay xuyên tường (Chiêu 1)
    if (hasWallBetween(getCenterX(), getCenterY(), playerCenterX, playerCenterY, room)) {
        if (dist <= 180.0) {
            startWallSnatch(player, room);
        }
        return;
    }

    // Tình huống 2: Cùng một không gian tối -> phục kích trực diện (Chiêu 3)
    faceToward(player);
    ambushCharge = Math.min(1.0, ambushCharge + 0.025);
    isArmActive = true;
    armStartX = getCenterX();
    armStartY = getCenterY();
    armEndX = armStartX + (toPlayerX / dist) * (65.0 * ambushCharge);
    armEndY = armStartY + (toPlayerY / dist) * (65.0 * ambushCharge);

    double toBossX = -toPlayerX / dist;
    double toBossY = -toPlayerY / dist;
    double lookDot = player.getFacingX() * toBossX + player.getFacingY() * toBossY;

    if (lookDot > 0.75 && dist < 170.0) {
        isArmActive = false;
        ambushCharge = 0.0;
        triggerPanicSprint(player, now);
        return;
    }

    if ((dist <= AMBUSH_LUNGE_RANGE || ambushCharge >= 1.0) && now >= nextSnatchTime) {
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

        if (now >= repelEndTime && (now >= safeZoneEndTime || dist > safeZoneRadius + 45.0)) {
            if (now < wallBanEndTime) {
                triggerPanicSprint(player, now);
            } else {
                state = State.SHADOW_AMBUSH;
            }
            return;
        }

        // Chỉ lùi khi nằm trong bán kính safe zone; chạm tường phía sau thì đứng co rúm chịu đòn
        if (dist <= safeZoneRadius + 20.0) {
            double repelSpeed = Math.max(1.0, getSpeed()) * 1.2;
            boolean moved = tryMove((awayX / dist) * repelSpeed, (awayY / dist) * repelSpeed, room);
            if (!moved && now >= wallBanEndTime) {
                triggerPanicSprint(player, now);
            }
        }
    }


    // =========================================================
    // CÁC HÀM HỖ TRỢ DI CHUYỂN & TƯỜNG
    // =========================================================
    @Override
public void takeDamage(int amount) {
    if (amount <= 0 || isDead() || submergedInWall) return;

    super.takeDamage(amount);

    if (getHp() <= 0) {
        enterDeathState();
        return;
    }

    if (state == State.SHADOW_AMBUSH && !blackoutPursuit) {
        long now = System.nanoTime();
        state = State.PANIC_SPRINT;
        sprintStartTime = now;
        sprintEndTime = now + SPRINT_DURATION_NANOS;
    }
}

private void enterDeathState() {
    if (state == State.DEATH) return;
    state = State.DEATH;
    deathStartTime = System.nanoTime();
    submergedInWall = false;
    isArmActive = false;
    isGrabbingPlayer = false;
    SoundService.play(SoundId.BOSS_DEATH_ROAR);
}

public boolean isDying() {
    return state == State.DEATH;
}

public int getDeathFrameIndex() {
    if (state != State.DEATH) return 0;
    long elapsed = Math.max(0L, System.nanoTime() - deathStartTime);
    int idx = (int) (elapsed / DEATH_FRAME_DURATION_NANOS);
    return Math.min(idx, DEATH_FRAME_COUNT - 1);
}

@Override
public boolean isDead() {
    if (getHp() <= 0 && state != State.DEATH) {
        enterDeathState();
    }
    return getHp() <= 0;
}

@Override
public boolean isRemovable() {
    if (state == State.DEATH) {
        long totalNanos = DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_NANOS + DEATH_CORPSE_HOLD_NANOS;
        return (System.nanoTime() - deathStartTime) >= totalNanos;
    }
    return false;
}

    public void onAlmondWaterUsed(double x, double y, double radius, long durationNanos) {
    this.safeZoneX = x;
    this.safeZoneY = y;
    this.safeZoneRadius = radius;
    this.safeZoneEndTime = System.nanoTime() + durationNanos;

    if (isGrabbingPlayer || isInsideSafeZone(getCenterX(), getCenterY())) {
        isGrabbingPlayer = false;
        submergedInWall = false;
        isArmActive = false;
        this.state = State.REPELLED;
    }
}

    // Gọi hàm này khi Player bấm phím vùng thoát lúc đang bị tóm
    public void onPlayerStruggle(Player player) {
        if (!isGrabbingPlayer || isWithinHitbox(player)) return;
        struggleProgress++;
        if (struggleProgress >= STRUGGLE_TO_ESCAPE) {
            releasePlayer(player);
            snatchPhase = SnatchPhase.RETRACTING;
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
            if (dx != 0) setFacingX(dx); // Cập nhật hướng mặt khi chạy
            return true;
        }
        return false;
    }
    private boolean canMoveTo(double nextX, double nextY, Room room) {
    if (room == null) return true;
    Rectangle nextBounds = new Rectangle((int) nextX, (int) nextY, getWidth(), getHeight());
    return !room.checkCollision(nextBounds);
}
private boolean isNearWall(Room room) {
        if (room == null) return true;
        int margin = 12;
        return !canMoveTo(getX() - margin, getY(), room)
            || !canMoveTo(getX() + margin, getY(), room)
            || !canMoveTo(getX(), getY() - margin, room)
            || !canMoveTo(getX(), getY() + margin, room);
    }

// Tìm hướng có bức tường gần nhất (4 hướng) để Boss áp sát ẩn nấp
private void moveTowardNearestWall(Room room) {
    double speed = Math.max(1.0, getSpeed());
    int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
    int bestDx = -1, bestDy = 0;
    int minSteps = Integer.MAX_VALUE;

    for (int[] d : dirs) {
        for (int step = 1; step <= 15; step++) {
            double testX = getX() + d[0] * step * 16;
            double testY = getY() + d[1] * step * 16;
            if (!canMoveTo(testX, testY, room)) {
                if (step < minSteps) {
                    minSteps = step;
                    bestDx = d[0];
                    bestDy = d[1];
                }
                break;
            }
        }
    }

    if (!tryMove(bestDx * speed, bestDy * speed, room)) {
        tryMove(bestDy * speed, bestDx * speed, room);
    }
}
   private void startWallSnatch(Player player, Room room) {
    long now = System.nanoTime();
    state = State.WALL_SNATCH;
    snatchPhase = SnatchPhase.TELEGRAPH;
    snatchTelegraphStartTime = now;
    nextSnatchTime = now + SNATCH_COOLDOWN_NANOS;
    isArmActive = true;
    armProgress = 0.0;

    double startX = getCenterX();
    double startY = getCenterY();
    targetX = player.getX() + player.getWidth() / 2.0;
    targetY = player.getY() + player.getHeight() / 2.0;

    armStartX = startX;
    armStartY = startY;

    if (!submergedInWall && room != null) {
        double dist = Math.hypot(targetX - startX, targetY - startY);
        int steps = (int) (dist / 8.0);
        boolean passedThroughWall = false;

        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double px = startX + (targetX - startX) * t;
            double py = startY + (targetY - startY) * t;
            Rectangle probe = new Rectangle((int) px - 4, (int) py - 4, 8, 8);

            if (room.checkCollision(probe)) {
                passedThroughWall = true;
                armStartX = px;
                armStartY = py;
            } else if (passedThroughWall) {
                armStartX = px;
                armStartY = py;
                break;
            }
        }
    }

    armEndX = armStartX;
    armEndY = armStartY;
    faceToward(player);
}

private boolean hasWallBetween(double x1, double y1, double x2, double y2, Room room) {
    if (room == null) return false;
    double dist = Math.hypot(x2 - x1, y2 - y1);
    int steps = (int) (dist / 8.0);
    for (int i = 1; i < steps; i++) {
        double t = (double) i / steps;
        double px = x1 + (x2 - x1) * t;
        double py = y1 + (y2 - y1) * t;
        if (room.checkCollision(new Rectangle((int) px - 4, (int) py - 4, 8, 8))) {
            return true;
        }
    }
    return false;
}

    public boolean isSnatchTelegraphing() {
        return state == State.WALL_SNATCH && snatchPhase == SnatchPhase.TELEGRAPH;
    }

    public double getSnatchTelegraphProgress() {
        if (!isSnatchTelegraphing()) {
            return 0.0;
        }
        return Math.min(1.0, Math.max(0.0,
                (System.nanoTime() - snatchTelegraphStartTime) / (double) SNATCH_TELEGRAPH_NANOS));
    }

    public double getTargetX() {
        return targetX;
    }

    public double getTargetY() {
        return targetY;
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
        case SHADOW_AMBUSH -> blackoutMoving ? "walk" : "idle";
        case IN_WALL -> "idle";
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
    updateBoss4(player, room, System.nanoTime());

    // Đảm bảo mở khóa di chuyển nếu Boss vừa bị đánh bật sang trạng thái khác lúc đang tóm
    if (!isGrabbingPlayer && player != null && player.isGrabbed()) {
        player.setGrabbed(false);
    }
}
// Trả về {minX, maxX, minY, maxY} là khung sàn sát 4 bức tường bên trong phòng
private double[] getWalkableBounds(Room room) {
    if (room == null) {
        return new double[]{getX(), getX(), getY(), getY()};
    }

    int w = room.getWidth();
    int h = room.getHeight();
    int padX = room.getPadX();
    int padY = room.getPadY();

    int minTx = Integer.MAX_VALUE, maxTx = Integer.MIN_VALUE;
    int minTy = Integer.MAX_VALUE, maxTy = Integer.MIN_VALUE;

    for (int tx = padX; tx < w - padX; tx++) {
        for (int ty = padY; ty < h - padY; ty++) {
            if (room.getTile(tx, ty) == TileType.FLOOR) {
                if (tx < minTx) minTx = tx;
                if (tx > maxTx) maxTx = tx;
                if (ty < minTy) minTy = ty;
                if (ty > maxTy) maxTy = ty;
            }
        }
    }

    if (minTx > maxTx || minTy > maxTy) {
        return new double[]{getX(), getX(), getY(), getY()};
    }

    double minX = minTx * Room.TILE_SIZE;
    double maxX = Math.max(minX, (maxTx + 1) * Room.TILE_SIZE - getWidth());
    double minY = minTy * Room.TILE_SIZE;
    double maxY = Math.max(minY, (maxTy + 1) * Room.TILE_SIZE - getHeight());
    return new double[]{minX, maxX, minY, maxY};
}

private double posToPerimeter(double x, double y, double[] b) {
    double minX = b[0], maxX = b[1], minY = b[2], maxY = b[3];
    double boxW = maxX - minX;
    double boxH = maxY - minY;
    double cx = Math.max(minX, Math.min(maxX, x));
    double cy = Math.max(minY, Math.min(maxY, y));

    double dTop = cy - minY;
    double dBot = maxY - cy;
    double dLeft = cx - minX;
    double dRight = maxX - cx;

    double minDist = Math.min(Math.min(dTop, dBot), Math.min(dLeft, dRight));
    if (minDist == dTop)   return cx - minX;
    if (minDist == dRight) return boxW + (cy - minY);
    if (minDist == dBot)   return boxW + boxH + (maxX - cx);
    return 2.0 * boxW + boxH + (maxY - cy);
}

private double[] perimeterToPos(double p, double[] b) {
    double minX = b[0], maxX = b[1], minY = b[2], maxY = b[3];
    double boxW = maxX - minX;
    double boxH = maxY - minY;

    if (p <= boxW) {
        return new double[]{minX + p, minY};
    } else if (p <= boxW + boxH) {
        return new double[]{maxX, minY + (p - boxW)};
    } else if (p <= 2.0 * boxW + boxH) {
        return new double[]{maxX - (p - boxW - boxH), maxY};
    } else {
        return new double[]{minX, maxY - (p - 2.0 * boxW - boxH)};
    }
}

public boolean isSubmergedInWall() {
    return submergedInWall;
}

    // Getters phục vụ GameRenderer
    public boolean isArmActive() { return isArmActive; }
    public double getArmStartX() { return armStartX; }
    public double getArmStartY() { return armStartY; }
    public double getArmEndX() { return armEndX; }
    public double getArmEndY() { return armEndY; }
    public boolean isSafeZoneActive() { return System.nanoTime() < safeZoneEndTime; }
    public double getSafeZoneX() { return safeZoneX; }
    public double getSafeZoneY() { return safeZoneY; }
    public double getSafeZoneRadius() { return safeZoneRadius; }

}
