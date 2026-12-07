package model.combatant.enemy.boss;

import audio.SoundId;
import audio.SoundService;
import map.Direction;
import map.Room;
import map.TileType;
import model.combatant.CombatTelegraph;
import model.combatant.player.Player;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Boss4 extends Boss {

    private static final String DEFAULT_NAME = "Duller";
    private static final int DEFAULT_MAX_HP = 360;
    private static final int DEFAULT_SPEED = 3;
    private static final int DEFAULT_BASE_DAMAGE = 25;
    private static final double DEFAULT_DETECTION_RANGE = 900;
    private static final double DEFAULT_HITBOX_RADIUS = 28.0;
    private static final int DEFAULT_WIDTH = 60;
    private static final int DEFAULT_HEIGHT = 90;
    private static final int DETOUR_STEP = Room.TILE_SIZE / 4;
    private static final int ENRAGE_HP_PERCENT = 55;

    private static final int DEATH_FRAME_COUNT = 4;
    private static final long DEATH_FRAME_DURATION_NANOS = 160_000_000L;
    private static final long DEATH_CORPSE_HOLD_NANOS = 350_000_000L;

    // --- Open-Floor Stalker & Wall Dive ---
    public static final long WALL_DIVE_COOLDOWN_NANOS = 5_000_000_000L;
    private static final long MIN_WALL_HIDE_BEFORE_SNATCH_NANOS = 320_000_000L;
    private static final long WALL_HIDE_DURATION_NANOS = 950_000_000L;
    private static final double WALL_SLIDE_MULTIPLIER = 2.5;
    private static final double SPRINT_MULTIPLIER = 2.4;
    private static final long SPRINT_DURATION_NANOS = 1_100_000_000L;
    private static final long BULLET_SPRINT_COOLDOWN_NANOS = 4_800_000_000L;
    private static final long MIN_SPRINT_BEFORE_DIVE_NANOS = 550_000_000L;

    // --- Shadow Slash ---
    private static final double SHADOW_SLASH_TRIGGER_RANGE = 145.0;
    private static final double SHADOW_SLASH_RADIUS = 125.0;
    private static final long SHADOW_SLASH_WINDUP_NANOS = 280_000_000L;
    private static final long SHADOW_SLASH_COOLDOWN_NANOS = 1_900_000_000L;
    private static final int SHADOW_SLASH_DAMAGE = 18;

    // --- Phantom Lunge ---
    private static final double PHANTOM_LUNGE_MAX_RANGE = 360.0;
    private static final double PHANTOM_LUNGE_LENGTH = 360.0;
    private static final int PHANTOM_LUNGE_HALF_WIDTH = 24;
    private static final long PHANTOM_LUNGE_WINDUP_NANOS = 320_000_000L;
    private static final long PHANTOM_LUNGE_COOLDOWN_P1_NANOS = 2_800_000_000L;
    private static final long PHANTOM_LUNGE_COOLDOWN_P2_NANOS = 2_100_000_000L;
    private static final long PHANTOM_LUNGE_DURATION_NANOS = 340_000_000L;
    private static final double PHANTOM_LUNGE_SPEED_MULTIPLIER = 4.5;
    private static final int PHANTOM_LUNGE_DAMAGE = 20;
    private static final long PHANTOM_LUNGE_STUN_MS = 140L;

    // --- Wall Snatch ---
    private static final double SNATCH_MAX_REACH = 480.0;
    private static final double SNATCH_VELOCITY_LEAD_FACTOR = 0.25;
    private static final double SNATCH_MAX_LEAD_PIXELS = 75.0;
    private static final double SNATCH_GRAB_RADIUS = 24.0;
    private static final long SNATCH_TELEGRAPH_NANOS = 340_000_000L;
    private static final long SNATCH_COOLDOWN_NANOS = 1_800_000_000L;
    private static final double SNATCH_EXTENSION_STEP = 0.095;
    private static final double SNATCH_RETRACT_STEP = 0.10;
    private static final double SNATCH_PULL_SPEED = 1.4;
    private static final int SNATCH_BLEED_DAMAGE = 3;
    private static final long SNATCH_BLEED_INTERVAL_NANOS = 450_000_000L;
    private static final int SNATCH_HEAVY_DAMAGE = 34;
    private static final int STRUGGLE_TO_ESCAPE = 8;

    // --- Exposed Punish Window ---
    private static final long EXPOSED_DURATION_P1_NANOS = 900_000_000L;
    private static final long EXPOSED_DURATION_P2_NANOS = 680_000_000L;
    private static final double EXPOSED_DAMAGE_MULTIPLIER = 1.30;

    // --- Almond Water ---
    private static final long WALL_BAN_DURATION_NANOS = 4_500_000_000L;

    public enum State {
        SHADOW_AMBUSH,
        SHADOW_SLASH,
        PHANTOM_LUNGE,
        WALL_SNATCH,
        PANIC_SPRINT,
        IN_WALL,
        REPELLED,
        EXPOSED,
        DEATH
    }

    private enum SnatchPhase {
        TELEGRAPH,
        EXTENDING,
        GRABBED,
        RETRACTING
    }

    private boolean blackoutPursuit;
    private boolean blackoutMoving;
    private final ArrayDeque<Point> blackoutRoute = new ArrayDeque<>();
    private double blackoutTargetX;
    private double blackoutTargetY;

    private State state = State.SHADOW_AMBUSH;
    private SnatchPhase snatchPhase = SnatchPhase.EXTENDING;

    private long deathStartTime;
    private boolean submergedInWall;
    private boolean floorMoving;

    // Player velocity tracking for Wall Snatch lead
    private boolean hasPrevPlayerPos;
    private double prevPlayerX;
    private double prevPlayerY;
    private double estPlayerVelX;
    private double estPlayerVelY;

    // Wall Dive & Panic Sprint timers
    private long nextWallDiveTime;
    private long wallEnterTime;
    private long wallHideEndTime;
    private double wallPerimeterPos;
    private long sprintStartTime;
    private long sprintEndTime;
    private long nextBulletSprintTime;
    private int turnSign = 1;

    // Shadow Slash
    private long slashWindupStart;
    private long nextShadowSlashTime;

    // Phantom Lunge
    private long lungeWindupStart;
    private long lungeStartTime;
    private long nextPhantomLungeTime;
    private boolean lungeActive;
    private boolean lungeHit;
    private double lungeDirX = 1.0;
    private double lungeDirY;

    // Wall Snatch
    private double armStartX;
    private double armStartY;
    private double armEndX;
    private double armEndY;
    private double targetX;
    private double targetY;
    private double armProgress;
    private boolean isArmActive;
    private boolean isGrabbingPlayer;
    private int struggleProgress;
    private long snatchTelegraphStartTime;
    private long nextSnatchTime;
    private long nextBleedTime;

    // Exposed
    private long exposedEndTime;

    // Almond Water
    private double safeZoneX;
    private double safeZoneY;
    private double safeZoneRadius;
    private long safeZoneEndTime;
    private boolean pendingAlmondKnockback;
    private long wallBanEndTime;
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

    public boolean isEnraged() {
        return !isDead() && getHp() * 100 < getMaxHp() * ENRAGE_HP_PERCENT;
    }

    public boolean isExposed() {
        return !isDead() && state == State.EXPOSED;
    }

    @Override
    public String getHealthBarTitle() {
        return isEnraged() ? getName() + "  [CUỒNG NỘ]" : getName();
    }

    @Override
    public boolean isHealthBarEnraged() {
        return isEnraged();
    }

    @Override
    public boolean isTargetable() {
        return !isDead() && !submergedInWall;
    }

    @Override
    public boolean ignoresCombatantCollision() {
        return submergedInWall;
    }

    public void updateBoss4(Player player, Room room, long now) {
        if (player == null) {
            return;
        }
        blackoutMoving = false;
        floorMoving = false;

        if (isDead() || state == State.DEATH) {
            releasePlayer(player);
            return;
        }

        updatePlayerVelocityEstimate(player);

        if (pendingAlmondKnockback) {
            pendingAlmondKnockback = false;
            releasePlayer(player);
            ejectFromWall(room);
            knockAwayFromSafeZone(room);
            enterExposed(player, now);
            return;
        }

        if (now < safeZoneEndTime) {
            if (submergedInWall || state == State.IN_WALL) {
                releasePlayer(player);
                ejectFromWall(room);
                knockAwayFromSafeZone(room);
                enterExposed(player, now);
                return;
            }
            if (isGrabbingPlayer || isInsideSafeZone(getCenterX(), getCenterY())) {
                releasePlayer(player);
                isArmActive = false;
                knockAwayFromSafeZone(room);
                enterExposed(player, now);
                return;
            }
        }

        if (blackoutPursuit && state == State.IN_WALL) {
            ejectFromWall(room);
            state = State.SHADOW_AMBUSH;
        }

        switch (state) {
            case EXPOSED -> handleExposed(now);
            case REPELLED -> handleRepelled(player, room, now);
            case PANIC_SPRINT -> handlePanicSprint(player, room, now);
            case IN_WALL -> handleInWall(player, room, now);
            case WALL_SNATCH -> handleWallSnatch(player, room, now);
            case SHADOW_SLASH -> handleShadowSlash(player, now);
            case PHANTOM_LUNGE -> handlePhantomLunge(player, room, now);
            case SHADOW_AMBUSH -> {
                if (blackoutPursuit) {
                    pursueDuringBlackout(player, room, now);
                } else {
                    handleShadowAmbush(player, room, now);
                }
            }
            case DEATH -> { }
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

    public void setBlackoutPursuit(boolean enabled) {
        if (blackoutPursuit != enabled) {
            blackoutPursuit = enabled;
            blackoutMoving = false;
            blackoutRoute.clear();
            if (state == State.SHADOW_AMBUSH) {
                isArmActive = false;
            }
        }
    }

    private void pursueDuringBlackout(Player player, Room room, long now) {
        double px = player.getCenterX();
        double py = player.getCenterY();
        double dist = Math.hypot(px - getCenterX(), py - getCenterY());
        if (dist <= SHADOW_SLASH_TRIGGER_RANGE && now >= nextShadowSlashTime) {
            blackoutRoute.clear();
            startShadowSlash(player, now);
            return;
        }
        if (dist <= PHANTOM_LUNGE_MAX_RANGE && now >= nextPhantomLungeTime
                && !hasWallBetween(getCenterX(), getCenterY(), px, py, room)) {
            blackoutRoute.clear();
            startPhantomLunge(player, now);
            return;
        }

        if (Math.hypot(px - blackoutTargetX, py - blackoutTargetY) >= Room.TILE_SIZE) {
            blackoutRoute.clear();
        }
        Point waypoint = blackoutRoute.peekFirst();
        if (waypoint != null && Math.hypot(waypoint.x - getX(), waypoint.y - getY()) < 0.5) {
            blackoutRoute.removeFirst();
        }
        if (blackoutRoute.isEmpty()) {
            blackoutMoving = stepToward(px - getWidth() / 2.0, py - getHeight() / 2.0, room);
            if (blackoutMoving || room == null) {
                return;
            }
            buildBlackoutDetour(room, px, py);
        }
        waypoint = blackoutRoute.peekFirst();
        if (waypoint != null) {
            blackoutMoving = stepToward(waypoint.x, waypoint.y, room);
            if (!blackoutMoving) {
                blackoutRoute.clear();
            }
        }
    }

    private boolean stepToward(double destX, double destY, Room room) {
        double dx = destX - getX();
        double dy = destY - getY();
        double distance = Math.hypot(dx, dy);
        if (distance < 0.5) {
            return false;
        }
        double dirX = dx / distance;
        double dirY = dy / distance;
        if (Math.abs(dirX) > 0.01) {
            setFacingX(dirX);
        }
        double scale = Math.min(1.0, Math.max(1, getSpeed()) / distance);
        return moveWithSteering(dirX * scale, dirY * scale, room);
    }

    private void buildBlackoutDetour(Room room, double tx, double ty) {
        blackoutTargetX = tx;
        blackoutTargetY = ty;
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
                double cx = next.x + getWidth() / 2.0;
                double cy = next.y + getHeight() / 2.0;
                if (Math.hypot(tx - cx, ty - cy) <= SHADOW_SLASH_TRIGGER_RANGE
                        && !hasWallBetween(cx, cy, tx, ty, room)) {
                    for (Point step = next; !step.equals(start); step = parents.get(step)) {
                        blackoutRoute.addFirst(step);
                    }
                    return;
                }
                queue.add(next);
            }
        }
    }

    // =========================================================
    // OPEN-FLOOR STALKER, SHADOW SLASH & PHANTOM LUNGE
    // =========================================================

    private void handleShadowAmbush(Player player, Room room, long now) {
        if (player.isDead()) {
            return;
        }
        double px = player.getCenterX();
        double py = player.getCenterY();
        double dist = Math.hypot(px - getCenterX(), py - getCenterY());

        if (dist <= SHADOW_SLASH_TRIGGER_RANGE && now >= nextShadowSlashTime) {
            startShadowSlash(player, now);
            return;
        }

        if (dist <= PHANTOM_LUNGE_MAX_RANGE && now >= nextPhantomLungeTime
                && !hasWallBetween(getCenterX(), getCenterY(), px, py, room)) {
            startPhantomLunge(player, now);
            return;
        }

        if (now >= nextWallDiveTime && now >= wallBanEndTime && !(now < safeZoneEndTime)) {
            if (isNearPerimeterWall(room)) {
                enterWall(room, now);
                return;
            }
            if (dist > SHADOW_SLASH_TRIGGER_RANGE) {
                double oldX = getX();
                double oldY = getY();
                moveTowardNearestWall(room);
                floorMoving = Math.hypot(getX() - oldX, getY() - oldY) > 0.05;
                if (isNearPerimeterWall(room)) {
                    enterWall(room, now);
                }
                return;
            }
        }

        double oldX = getX();
        double oldY = getY();
        chase(player, room);
        floorMoving = Math.hypot(getX() - oldX, getY() - oldY) > 0.05;
    }

    private void startShadowSlash(Player player, long now) {
        faceToward(player);
        state = State.SHADOW_SLASH;
        slashWindupStart = now;
        nextShadowSlashTime = now + SHADOW_SLASH_COOLDOWN_NANOS;
        isArmActive = false;
    }

    private void handleShadowSlash(Player player, long now) {
        if (now - slashWindupStart < SHADOW_SLASH_WINDUP_NANOS) {
            return;
        }
        SoundService.play(SoundId.BOSS_SWISH);
        if (isCircleIntersectingHurtBox(getCenterX(), getCenterY(), SHADOW_SLASH_RADIUS, player)) {
            player.takeDamage(SHADOW_SLASH_DAMAGE, this);
        }
        enterExposed(player, now);
    }

    private void startPhantomLunge(Player player, long now) {
        faceToward(player);
        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double len = Math.hypot(dx, dy);
        if (len > 0.001) {
            lungeDirX = dx / len;
            lungeDirY = dy / len;
        } else {
            lungeDirX = getFacingX() >= 0 ? 1.0 : -1.0;
            lungeDirY = 0.0;
        }
        state = State.PHANTOM_LUNGE;
        lungeWindupStart = now;
        lungeActive = false;
        lungeHit = false;
        long cd = isEnraged() ? PHANTOM_LUNGE_COOLDOWN_P2_NANOS : PHANTOM_LUNGE_COOLDOWN_P1_NANOS;
        nextPhantomLungeTime = now + cd;
        isArmActive = false;
    }

    private void handlePhantomLunge(Player player, Room room, long now) {
        if (!lungeActive) {
            if (now - lungeWindupStart >= PHANTOM_LUNGE_WINDUP_NANOS) {
                lungeActive = true;
                lungeStartTime = now;
                SoundService.play(SoundId.BOSS4_ROAR);
                SoundService.play(SoundId.BOSS_SWISH);
            }
            return;
        }

        double oldX = getX();
        double oldY = getY();
        move(lungeDirX * PHANTOM_LUNGE_SPEED_MULTIPLIER, lungeDirY * PHANTOM_LUNGE_SPEED_MULTIPLIER, room);
        floorMoving = Math.hypot(getX() - oldX, getY() - oldY) > 0.4;

        if (!lungeHit && isWithinHitbox(player)) {
            player.takeDamage(PHANTOM_LUNGE_DAMAGE, this);
            player.applyStun(PHANTOM_LUNGE_STUN_MS);
            lungeHit = true;
        }

        if (now - lungeStartTime >= PHANTOM_LUNGE_DURATION_NANOS || !floorMoving) {
            enterExposed(player, now);
        }
    }

    private void enterExposed(Player player, long now) {
        releasePlayer(player);
        submergedInWall = false;
        isArmActive = false;
        lungeActive = false;
        state = State.EXPOSED;
        long duration = isEnraged() ? EXPOSED_DURATION_P2_NANOS : EXPOSED_DURATION_P1_NANOS;
        exposedEndTime = now + duration;
    }

    private void handleExposed(long now) {
        if (now >= exposedEndTime) {
            state = State.SHADOW_AMBUSH;
        }
    }

    // =========================================================
    // WALL DIVE & WALL SNATCH
    // =========================================================

    private void enterWall(Room room, long now) {
        if (now < wallBanEndTime || now < nextWallDiveTime) {
            return;
        }
        submergedInWall = true;
        isArmActive = false;
        state = State.IN_WALL;
        wallEnterTime = now;
        wallHideEndTime = now + WALL_HIDE_DURATION_NANOS;
        nextWallDiveTime = now + WALL_DIVE_COOLDOWN_NANOS;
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

        double targetP = posToPerimeter(player.getX(), player.getY(), bounds);
        double diff = targetP - wallPerimeterPos;
        if (diff > perimeter / 2.0) diff -= perimeter;
        if (diff < -perimeter / 2.0) diff += perimeter;

        double slideSpeed = Math.max(1.0, getSpeed()) * WALL_SLIDE_MULTIPLIER;
        double step = Math.signum(diff) * Math.min(Math.abs(diff), slideSpeed);
        wallPerimeterPos = ((wallPerimeterPos + step) % perimeter + perimeter) % perimeter;

        double[] pos = perimeterToPos(wallPerimeterPos, bounds);
        setX(pos[0]);
        setY(pos[1]);

        double playerCenterX = player.getCenterX();
        double playerCenterY = player.getCenterY();
        double distToPlayer = Math.hypot(playerCenterX - getCenterX(), playerCenterY - getCenterY());

        boolean canStrike = (now - wallEnterTime) >= MIN_WALL_HIDE_BEFORE_SNATCH_NANOS;
        boolean playerProtected = (now < safeZoneEndTime) && isInsideSafeZone(playerCenterX, playerCenterY);

        if (canStrike && now >= nextSnatchTime && distToPlayer <= SNATCH_MAX_REACH && !playerProtected) {
            startWallSnatch(player, room, now);
            return;
        }

        if (now >= wallHideEndTime) {
            ejectFromWall(room);
            state = State.SHADOW_AMBUSH;
        }
    }

    private void startWallSnatch(Player player, Room room, long now) {
        state = State.WALL_SNATCH;
        snatchPhase = SnatchPhase.TELEGRAPH;
        snatchTelegraphStartTime = now;
        nextSnatchTime = now + SNATCH_COOLDOWN_NANOS;
        isArmActive = true;
        armProgress = 0.0;

        double startX = getCenterX();
        double startY = getCenterY();
        double playerCenterX = player.getCenterX();
        double playerCenterY = player.getCenterY();

        double travelTicks = 1.0 / SNATCH_EXTENSION_STEP;
        double leadX = estPlayerVelX * travelTicks * SNATCH_VELOCITY_LEAD_FACTOR;
        double leadY = estPlayerVelY * travelTicks * SNATCH_VELOCITY_LEAD_FACTOR;
        double leadLen = Math.hypot(leadX, leadY);
        if (leadLen > SNATCH_MAX_LEAD_PIXELS) {
            leadX = leadX / leadLen * SNATCH_MAX_LEAD_PIXELS;
            leadY = leadY / leadLen * SNATCH_MAX_LEAD_PIXELS;
        }

        double aimX = playerCenterX + leadX;
        double aimY = playerCenterY + leadY;
        double aimDx = aimX - startX;
        double aimDy = aimY - startY;
        double aimDist = Math.hypot(aimDx, aimDy);
        if (aimDist > SNATCH_MAX_REACH && aimDist > 0.001) {
            aimX = startX + (aimDx / aimDist) * SNATCH_MAX_REACH;
            aimY = startY + (aimDy / aimDist) * SNATCH_MAX_REACH;
        }

        targetX = aimX;
        targetY = aimY;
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
                armProgress = Math.min(1.0, armProgress + SNATCH_EXTENSION_STEP);
                armEndX = armStartX + (targetX - armStartX) * armProgress;
                armEndY = armStartY + (targetY - armStartY) * armProgress;

                boolean playerProtected = (now < safeZoneEndTime)
                        && isInsideSafeZone(playerCenterX, playerCenterY);
                boolean caught = !playerProtected && !player.isInvulnerable()
                        && isCircleIntersectingHurtBox(armEndX, armEndY, SNATCH_GRAB_RADIUS, player);

                if (caught) {
                    isGrabbingPlayer = true;
                    struggleProgress = 0;
                    nextBleedTime = now + SNATCH_BLEED_INTERVAL_NANOS;
                    player.setGrabbed(true);
                    snatchPhase = SnatchPhase.GRABBED;
                    SoundService.play(SoundId.BOSS4_GRAB);
                } else if (armProgress >= 1.0) {
                    snatchPhase = SnatchPhase.RETRACTING;
                }
            }
            case GRABBED -> updateGrab(player, room, now);
            case RETRACTING -> {
                armProgress = Math.max(0.0, armProgress - SNATCH_RETRACT_STEP);
                if (armProgress <= 0.0) {
                    armProgress = 0.0;
                    isArmActive = false;
                    ejectFromWall(room);
                    enterExposed(player, now);
                } else {
                    armEndX = armStartX + (armEndX - armStartX) * armProgress;
                    armEndY = armStartY + (armEndY - armStartY) * armProgress;
                }
            }
        }
    }

    private void updateGrab(Player player, Room room, long now) {
        if (now >= nextBleedTime) {
            player.takeDirectDamage(SNATCH_BLEED_DAMAGE);
            nextBleedTime = now + SNATCH_BLEED_INTERVAL_NANOS;
            if (player.isDead()) {
                releasePlayer(player);
                snatchPhase = SnatchPhase.RETRACTING;
                return;
            }
        }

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
    // PANIC SPRINT & REPULSION
    // =========================================================

    private void handlePanicSprint(Player player, Room room, long now) {
        if (now >= sprintEndTime) {
            if (isNearPerimeterWall(room) && now >= nextWallDiveTime && now >= wallBanEndTime) {
                enterWall(room, now);
            } else {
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
        floorMoving = moved;
        if (!moved) {
            if (now - sprintStartTime >= MIN_SPRINT_BEFORE_DIVE_NANOS
                    && isNearPerimeterWall(room)
                    && now >= nextWallDiveTime && now >= wallBanEndTime) {
                enterWall(room, now);
                return;
            }

            double perpX = -dirY * turnSign;
            double perpY = dirX * turnSign;
            if (!tryMove(perpX * sprintSpeed, perpY * sprintSpeed, room)) {
                turnSign = -turnSign;
                if (!tryMove(-perpX * sprintSpeed, -perpY * sprintSpeed, room)) {
                    if (isNearPerimeterWall(room) && now >= nextWallDiveTime && now >= wallBanEndTime) {
                        enterWall(room, now);
                    } else {
                        state = State.SHADOW_AMBUSH;
                    }
                    return;
                }
            }
            floorMoving = true;
        }
    }

    private void handleRepelled(Player player, Room room, long now) {
        double awayX = getCenterX() - safeZoneX;
        double awayY = getCenterY() - safeZoneY;
        double dist = Math.hypot(awayX, awayY);
        if (dist == 0) {
            awayX = 1;
            dist = 1;
        }

        if (now >= repelEndTime && (now >= safeZoneEndTime || dist > safeZoneRadius + 45.0)) {
            enterExposed(player, now);
            return;
        }

        if (dist <= safeZoneRadius + 20.0) {
            double repelSpeed = Math.max(1.0, getSpeed()) * 1.2;
            boolean moved = tryMove((awayX / dist) * repelSpeed, (awayY / dist) * repelSpeed, room);
            floorMoving = moved;
            if (!moved && now >= wallBanEndTime && now >= nextWallDiveTime) {
                enterWall(room, now);
            }
        }
    }

    private void ejectFromWall(Room room) {
        submergedInWall = false;
        isArmActive = false;
        isGrabbingPlayer = false;

        if (room == null) {
            return;
        }

        double[] bounds = getWalkableBounds(room);
        double roomCenterX = (bounds[0] + bounds[1]) / 2.0;
        double roomCenterY = (bounds[2] + bounds[3]) / 2.0;

        double toCenterX = roomCenterX - getX();
        double toCenterY = roomCenterY - getY();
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

    private void knockAwayFromSafeZone(Room room) {
        double awayX = getCenterX() - safeZoneX;
        double awayY = getCenterY() - safeZoneY;
        double dist = Math.hypot(awayX, awayY);
        if (dist < 0.001) {
            awayX = 1.0;
            awayY = 0.0;
            dist = 1.0;
        }
        double dirX = awayX / dist;
        double dirY = awayY / dist;
        for (int step = 0; step < 8; step++) {
            if (!tryMove(dirX * 10.0, dirY * 10.0, room)) {
                break;
            }
        }
    }

    // =========================================================
    // DAMAGE, ALMOND WATER & STRUGGLE
    // =========================================================

    @Override
    public void takeDamage(int amount) {
        if (amount <= 0 || isDead() || submergedInWall) {
            return;
        }

        int effectiveDamage = state == State.EXPOSED
                ? Math.max(1, (int) Math.round(amount * EXPOSED_DAMAGE_MULTIPLIER))
                : amount;
        super.takeDamage(effectiveDamage);

        if (getHp() <= 0) {
            enterDeathState();
            return;
        }

        long now = System.nanoTime();
        if (state == State.SHADOW_AMBUSH && !blackoutPursuit && now >= nextBulletSprintTime) {
            nextBulletSprintTime = now + BULLET_SPRINT_COOLDOWN_NANOS;
            triggerPanicSprint(null, now);
        }
    }

    private void enterDeathState() {
        if (state == State.DEATH) {
            return;
        }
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
        if (state != State.DEATH) {
            return 0;
        }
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
        long now = System.nanoTime();
        this.safeZoneX = x;
        this.safeZoneY = y;
        this.safeZoneRadius = radius;
        this.safeZoneEndTime = now + durationNanos;
        this.wallBanEndTime = now + WALL_BAN_DURATION_NANOS;

        if (isGrabbingPlayer || submergedInWall || state == State.IN_WALL
                || state == State.WALL_SNATCH || isInsideSafeZone(getCenterX(), getCenterY())) {
            isGrabbingPlayer = false;
            submergedInWall = false;
            isArmActive = false;
            pendingAlmondKnockback = true;
            this.repelEndTime = now + 250_000_000L;
        }
    }

    public void onPlayerStruggle(Player player) {
        if (!isGrabbingPlayer || isWithinHitbox(player)) {
            return;
        }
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

    // =========================================================
    // GEOMETRY & TELEGRAPHS
    // =========================================================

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

    private boolean isNearPerimeterWall(Room room) {
        if (room == null) {
            return true;
        }
        double[] b = getWalkableBounds(room);
        double margin = 16.0;
        return getX() <= b[0] + margin
                || getX() >= b[1] - margin
                || getY() <= b[2] + margin
                || getY() >= b[3] - margin;
    }

    private void moveTowardNearestWall(Room room) {
        if (room == null) {
            return;
        }
        double[] b = getWalkableBounds(room);
        double dLeft = Math.max(0.0, getX() - b[0]);
        double dRight = Math.max(0.0, b[1] - getX());
        double dTop = Math.max(0.0, getY() - b[2]);
        double dBottom = Math.max(0.0, b[3] - getY());
        double min = Math.min(Math.min(dLeft, dRight), Math.min(dTop, dBottom));

        double dirX = 0.0;
        double dirY = 0.0;
        if (min == dLeft) dirX = -1.0;
        else if (min == dRight) dirX = 1.0;
        else if (min == dTop) dirY = -1.0;
        else dirY = 1.0;

        if (dirX != 0) {
            setFacingX(dirX);
        }
        moveWithSteering(dirX, dirY, room);
    }

    private boolean hasWallBetween(double x1, double y1, double x2, double y2, Room room) {
        if (room == null) {
            return false;
        }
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

    @Override
    public List<CombatTelegraph> getTelegraphs() {
        if (isDead()) {
            return List.of();
        }
        long now = System.nanoTime();
        if (state == State.SHADOW_SLASH) {
            double progress = Math.min(1.0, Math.max(0.0,
                    (now - slashWindupStart) / (double) SHADOW_SLASH_WINDUP_NANOS));
            return List.of(new CombatTelegraph.Circle(
                    getCenterX(), getCenterY(), SHADOW_SLASH_RADIUS, progress, false));
        }
        if (state == State.PHANTOM_LUNGE && !lungeActive) {
            double progress = Math.min(1.0, Math.max(0.0,
                    (now - lungeWindupStart) / (double) PHANTOM_LUNGE_WINDUP_NANOS));
            return List.of(new CombatTelegraph.Line(
                    getCenterX(), getCenterY(), lungeDirX, lungeDirY,
                    PHANTOM_LUNGE_LENGTH, PHANTOM_LUNGE_HALF_WIDTH, progress));
        }
        if (isSnatchTelegraphing()) {
            return List.of(new CombatTelegraph.Tether(
                    armStartX, armStartY, targetX, targetY, getSnatchTelegraphProgress()));
        }
        return List.of();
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
            case PANIC_SPRINT, PHANTOM_LUNGE -> "walk";
            case SHADOW_SLASH, WALL_SNATCH -> "attack";
            case REPELLED, EXPOSED -> "hurt";
            case DEATH -> "death";
            case SHADOW_AMBUSH -> (blackoutMoving || floorMoving) ? "walk" : "idle";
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

        if (!isGrabbingPlayer && player != null && player.isGrabbed()) {
            player.setGrabbed(false);
        }
    }

    private double[] getWalkableBounds(Room room) {
        if (room == null) {
            return new double[]{getX(), getX(), getY(), getY()};
        }

        int w = room.getWidth();
        int h = room.getHeight();
        int padX = room.getPadX();
        int padY = room.getPadY();

        int minTx = Integer.MAX_VALUE;
        int maxTx = Integer.MIN_VALUE;
        int minTy = Integer.MAX_VALUE;
        int maxTy = Integer.MIN_VALUE;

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
        double minX = b[0];
        double maxX = b[1];
        double minY = b[2];
        double maxY = b[3];
        double boxW = maxX - minX;
        double boxH = maxY - minY;
        double cx = Math.max(minX, Math.min(maxX, x));
        double cy = Math.max(minY, Math.min(maxY, y));

        double dTop = cy - minY;
        double dBot = maxY - cy;
        double dLeft = cx - minX;
        double dRight = maxX - cx;

        double minDist = Math.min(Math.min(dTop, dBot), Math.min(dLeft, dRight));
        if (minDist == dTop) return cx - minX;
        if (minDist == dRight) return boxW + (cy - minY);
        if (minDist == dBot) return boxW + boxH + (maxX - cx);
        return 2.0 * boxW + boxH + (maxY - cy);
    }

    private double[] perimeterToPos(double p, double[] b) {
        double minX = b[0];
        double maxX = b[1];
        double minY = b[2];
        double maxY = b[3];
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
