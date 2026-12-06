
package model.combatant.enemy.boss.boss2;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import model.combatant.CombatTelegraph;
import model.combatant.enemy.Enemy;
import model.combatant.Projectile;
import model.combatant.RoomEffect;
import model.combatant.enemy.boss.Boss;
import model.combatant.enemy.boss.BossEncounterMember;
import model.pickup.FirearmPickup;
import model.pickup.Pickup;
import model.combatant.player.Player;
import model.prop.RoomProp;
import model.weapon.firearm.Ak47;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

public class Boss2 extends Boss implements BossEncounterMember {

    // =========================
    // CHỈ SỐ CƠ BẢN
    // =========================

    private static final String DEFAULT_NAME = "The Boiler Cathedral";
    private static final int DEFAULT_MAX_HP = 320;
    private static final int DEFAULT_SPEED = 2;
    private static final int DEFAULT_BASE_DAMAGE = 12;
    private static final double DEFAULT_DETECTION_RANGE = 900;
    private static final double DEFAULT_HITBOX_RADIUS = 68;
    private static final int DEFAULT_WIDTH = 160;
    private static final int DEFAULT_HEIGHT = 160;

    // =========================
    // KỸ NĂNG PHUN AXIT
    // =========================

    private static final int ACID_DAMAGE = 12;
    private static final long ACID_COOLDOWN_PHASE1 = 2_200_000_000L;
    private static final long ACID_COOLDOWN_PHASE2 = 1_700_000_000L;
    private static final long BURST_SHOT_INTERVAL = 200_000_000L;
    private static final double PHASE2_HP_THRESHOLD = 0.65;
    private static final double ACID_FAN_ANGLE_RAD = Math.toRadians(15.0);
    private static final double MAX_AIM_LEAD_PIXELS = 80.0;
    private static final double BODY_TRAIL_STEP_DIST = 56.0;
    private static final double SURGE_TRAIL_STEP_DIST = 34.0;

    private static final long ATTACK_ANIMATION_DURATION = 420_000_000L;
    private boolean attackAnimActive;
    private long attackAnimationStart;
    private long attackAnimationEnd;
    private int acidVolleyCount;
    private int burstShotsRemaining;

    // =========================
    // KỸ NĂNG NỔ AXIT
    // =========================

    private static final int EXPLOSION_DAMAGE = 20;
    private static final double EXPLOSION_TRIGGER_RANGE = 110;
    private static final double EXPLOSION_RADIUS = 130;

    private static final long EXPLOSION_COOLDOWN = 4_200_000_000L;
    private static final long EXPLOSION_CHARGE_DURATION = 520_000_000L;
    private static final long EXPLOSION_DURATION = 500_000_000L;

    private boolean hasExploded;
    private long lastExplosion;
    private long explosionChargeStart;
    private long explosionStart;
    private boolean explosionCharging;
    private boolean exploding;

    // =========================
    // KỸ NĂNG LAO TĂNG ÁP (GAP CLOSER)
    // =========================

    private static final double SURGE_TRIGGER_RANGE = 180.0;
    private static final double SURGE_TELEGRAPH_LENGTH = 280.0;
    private static final int SURGE_HALF_WIDTH = 48;
    private static final long SURGE_WINDUP_NANOS = 520_000_000L;
    private static final long SURGE_DURATION_NANOS = 420_000_000L;
    private static final double SURGE_SPEED_MULTIPLIER = 3.4;
    private static final int SURGE_DAMAGE = 16;
    private static final long SURGE_COOLDOWN_PHASE1 = 5_500_000_000L;
    private static final long SURGE_COOLDOWN_PHASE2 = 4_000_000_000L;

    private boolean surgeWindup;
    private long surgeWindupStart;
    private boolean surging;
    private long surgeStartTime;
    private boolean hasSurged;
    private long lastSurgeTime;
    private double surgeDirX = 1.0;
    private double surgeDirY;
    private boolean surgeHit;

    // =========================
    // MƯA AXIT VÙNG CHỌN (PHASE 2 MORTARS)
    // =========================

    private static final long MORTAR_COOLDOWN_NANOS = 5_200_000_000L;
    private static final long MORTAR_TELEGRAPH_NANOS = 850_000_000L;
    private static final double MORTAR_RADIUS = 74.0;
    private static final int MORTAR_DAMAGE = 16;

    private record MortarZone(double x, double y, long startNanos, long durationNanos) {}

    private final List<MortarZone> activeMortars = new ArrayList<>();
    private final List<RoomEffect> pendingEffects = new ArrayList<>();
    private boolean hasUsedMortar;
    private long lastMortarTime;

    // =========================
    // KỸ NĂNG TÁCH ĐÔI & DI CHUYỂN
    // =========================

    private static final double SPLIT_HP_THRESHOLD = 0.38;
    private static final long SPLIT_ANIMATION_DURATION = 700_000_000L;
    private static final long STRAFE_FLIP_INTERVAL_NANOS = 2_000_000_000L;
    private static final int DEATH_FRAME_COUNT = 8;
    private static final int DEATH_FRAME_DURATION_MS = 110;
    private static final long DEATH_ANIMATION_DURATION = (long) DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_MS * 1_000_000L;

    private boolean splitTriggered;
    private long splitAnimationStart;
    private long splitAnimationEnd;
    private int strafeSign = 1;
    private boolean hasStrafeFlipped;
    private long nextStrafeFlipTime;
    private Point2D.Double lastTrailPosition;
    private boolean hasPrevPlayerPos;
    private double prevPlayerX;
    private double prevPlayerY;
    private double estPlayerVelX;
    private double estPlayerVelY;

    // =========================
    // TRẠNG THÁI ANIMATION
    // =========================

    private boolean moving;


    // =========================
    // CONSTRUCTOR
    // =========================

    public Boss2() {
        this(DEFAULT_HITBOX_RADIUS);
    }

    public Boss2(double hitboxRadius) {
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

    // =========================
    // CẬP NHẬT HÀNH VI
    // =========================

    @Override
    public void updateBehavior(Player player, Room room) {

        long now = System.nanoTime();

        if (exploding && now - explosionStart >= EXPLOSION_DURATION) {
            exploding = false;
        }

        if (isDead() || player == null || player.isDead()) {
            clearTransientAttacks();
            return;
        }

        if (splitTriggered) {
            clearTransientAttacks();
            return;
        }

        updatePlayerVelocityEstimate(player);
        updateMortars(player, now);

        if (!canDetect(player)) {
            clearTransientAttacks();
            return;
        }

        if (surgeWindup) {
            moving = false;
            if (now - surgeWindupStart >= SURGE_WINDUP_NANOS) {
                surgeWindup = false;
                surging = true;
                surgeStartTime = now;
                lastSurgeTime = now;
                hasSurged = true;
                surgeHit = false;
                SoundService.play(SoundId.BOSS_SWISH);
            }
            return;
        }

        if (surging) {
            updateSurge(player, room, now);
            return;
        }

        faceToward(player);
        recordAcidTrailIfMoved(SURGE_TRAIL_STEP_DIST, BODY_TRAIL_STEP_DIST, false);

        double distance = distanceTo(player);
        boolean phase2 = isPhase2();

        // KỸ NĂNG NỔ AXIT (CÓ TELEGRAPH)
        if (explosionCharging) {
            moving = false;
            if (now - explosionChargeStart >= EXPLOSION_CHARGE_DURATION) {
                explosionCharging = false;
                exploding = true;
                explosionStart = now;
                lastExplosion = now;
                hasExploded = true;
                SoundService.play(SoundId.BOSS2_ACID_EXPLOSION);

                if (isCircleIntersectingHurtBox(getCenterX(), getCenterY(), EXPLOSION_RADIUS, player)) {
                    player.takeDamage(EXPLOSION_DAMAGE, this);
                }
                pendingEffects.add(new AcidTrail(getCenterX(), getCenterY()));
            }
            return;
        }

        boolean explosionReady = !hasExploded || now - lastExplosion >= EXPLOSION_COOLDOWN;
        if (distance <= EXPLOSION_TRIGGER_RANGE && !exploding && explosionReady) {
            explosionCharging = true;
            explosionChargeStart = now;
            moving = false;
            return;
        }

        // KỸ NĂNG LAO TĂNG ÁP KHI ĐỊCH GIỮ KHOẢNG CÁCH XA
        long surgeCooldown = phase2 ? SURGE_COOLDOWN_PHASE2 : SURGE_COOLDOWN_PHASE1;
        if (distance >= SURGE_TRIGGER_RANGE && (!hasSurged || now - lastSurgeTime >= surgeCooldown)) {
            startSurgeWindup(player, now);
            return;
        }

        // KỸ NĂNG MƯA AXIT PHASE 2
        if (phase2 && (!hasUsedMortar || now - lastMortarTime >= MORTAR_COOLDOWN_NANOS)) {
            spawnMortarVolley(player, room, now);
            hasUsedMortar = true;
            lastMortarTime = now;
        }

        // DI CHUYỂN VÀ PHUN AXIT
        if (distance > 200) {
            moving = chaseAndTrack(player, room);
        } else if (distance >= 95) {
            if (!hasStrafeFlipped || now - nextStrafeFlipTime >= 0L) {
                strafeSign = -strafeSign;
                nextStrafeFlipTime = now + STRAFE_FLIP_INTERVAL_NANOS;
                hasStrafeFlipped = true;
            }
            double dx = player.getCenterX() - getCenterX();
            double dy = player.getCenterY() - getCenterY();
            double len = Math.hypot(dx, dy);
            if (len > 0.001) {
                double sx = (-dy / len) * strafeSign;
                double sy = (dx / len) * strafeSign;
                moving = moveAndTrack(sx, sy, room);
                if (!moving) {
                    strafeSign = -strafeSign;
                }
            } else {
                moving = false;
            }
        } else if (!explosionReady) {
            double dx = getCenterX() - player.getCenterX();
            double dy = getCenterY() - player.getCenterY();
            double len = Math.hypot(dx, dy);
            if (len > 0.001) {
                moving = moveAndTrack((dx / len) * 0.85, (dy / len) * 0.85, room);
            } else {
                moving = false;
            }
        } else {
            moving = false;
        }

        queueAcidSpitAction(player, now, phase2);
    }

    private boolean isPhase2() {
        return !isDead() && getHp() <= getMaxHp() * PHASE2_HP_THRESHOLD;
    }

    private void clearTransientAttacks() {
        explosionCharging = false;
        exploding = false;
        surgeWindup = false;
        surging = false;
        burstShotsRemaining = 0;
        activeMortars.clear();
        moving = false;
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

    private void startSurgeWindup(Player player, long now) {
        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double len = Math.hypot(dx, dy);
        if (len > 0.001) {
            surgeDirX = dx / len;
            surgeDirY = dy / len;
        } else {
            surgeDirX = getFacingX() >= 0 ? 1.0 : -1.0;
            surgeDirY = 0.0;
        }
        faceToward(player);
        surgeWindup = true;
        surgeWindupStart = now;
        moving = false;
        SoundService.play(SoundId.BOSS2_ROAR);
    }

    private void updateSurge(Player player, Room room, long now) {
        double prevX = getX();
        double prevY = getY();
        move(surgeDirX * SURGE_SPEED_MULTIPLIER, surgeDirY * SURGE_SPEED_MULTIPLIER, room);
        moving = Math.hypot(getX() - prevX, getY() - prevY) > 0.4;
        recordAcidTrailIfMoved(SURGE_TRAIL_STEP_DIST, SURGE_TRAIL_STEP_DIST, true);

        if (!surgeHit && isWithinHitbox(player)) {
            player.takeDamage(SURGE_DAMAGE, this);
            surgeHit = true;
        }

        if (!moving || now - surgeStartTime >= SURGE_DURATION_NANOS) {
            surging = false;
            moving = false;
            if (distanceTo(player) <= EXPLOSION_TRIGGER_RANGE
                    && (!hasExploded || now - lastExplosion >= EXPLOSION_COOLDOWN)) {
                explosionCharging = true;
                explosionChargeStart = now;
            }
        }
    }

    private void spawnMortarVolley(Player player, Room room, long now) {
        double px = player.getCenterX();
        double py = player.getCenterY();
        double leadX = px + Math.max(-MAX_AIM_LEAD_PIXELS, Math.min(MAX_AIM_LEAD_PIXELS, estPlayerVelX * 14.0));
        double leadY = py + Math.max(-MAX_AIM_LEAD_PIXELS, Math.min(MAX_AIM_LEAD_PIXELS, estPlayerVelY * 14.0));
        addClampedMortar(room, leadX, leadY, now);

        double tangentX = -surgeDirY;
        double tangentY = surgeDirX;
        double sideOffset = ((acidVolleyCount % 2 == 0) ? 1.0 : -1.0) * 115.0;
        addClampedMortar(room, leadX + tangentX * sideOffset, leadY + tangentY * sideOffset, now);
    }

    private void addClampedMortar(Room room, double x, double y, long now) {
        if (room != null) {
            double minX = (room.getPadX() + 2) * Room.TILE_SIZE + 24;
            double maxX = (room.getWidth() - room.getPadX() - 2) * Room.TILE_SIZE - 24;
            double minY = (room.getPadY() + 4) * Room.TILE_SIZE + 24;
            double maxY = (room.getHeight() - room.getPadY() - 2) * Room.TILE_SIZE - 24;
            x = Math.max(minX, Math.min(maxX, x));
            y = Math.max(minY, Math.min(maxY, y));
        }
        activeMortars.add(new MortarZone(x, y, now, MORTAR_TELEGRAPH_NANOS));
    }

    private void updateMortars(Player player, long now) {
        Iterator<MortarZone> it = activeMortars.iterator();
        while (it.hasNext()) {
            MortarZone zone = it.next();
            if (now - zone.startNanos() >= zone.durationNanos()) {
                it.remove();
                SoundService.play(SoundId.BOSS2_ACID_EXPLOSION, 0.7f);
                if (isCircleIntersectingHurtBox(zone.x(), zone.y(), MORTAR_RADIUS, player)) {
                    player.takeDamage(MORTAR_DAMAGE, player.getCenterX() - zone.x(), player.getCenterY() - zone.y());
                }
                pendingEffects.add(new AcidTrail(zone.x(), zone.y()));
            }
        }
    }

    private void recordAcidTrailIfMoved(double surgeStep, double bodyStep, boolean isSurge) {
        double threshold = isSurge ? surgeStep : bodyStep;
        if (lastTrailPosition == null) {
            lastTrailPosition = new Point2D.Double(getCenterX(), getCenterY());
            return;
        }
        if (lastTrailPosition.distance(getCenterX(), getCenterY()) >= threshold) {
            pendingEffects.add(new AcidTrail(lastTrailPosition.x, lastTrailPosition.y));
            lastTrailPosition.setLocation(getCenterX(), getCenterY());
        }
    }

    private void queueAcidSpitAction(Player player, long now, boolean phase2) {
        if (burstShotsRemaining > 0) {
            boolean lastBurstShot = burstShotsRemaining == 1;
            long nextCooldown = lastBurstShot ? ACID_COOLDOWN_PHASE2 : BURST_SHOT_INTERVAL;
            if (requestAction(nextCooldown, (currentRoom, spawnProjectile) -> {
                burstShotsRemaining = Math.max(0, burstShotsRemaining - 1);
                return firePredictedSingleAcid(player, spawnProjectile);
            })) {
                attackAnimActive = true;
                attackAnimationStart = now;
                attackAnimationEnd = now + ATTACK_ANIMATION_DURATION;
            }
            return;
        }

        int phase2Step = phase2 ? Math.floorMod(acidVolleyCount, 3) : 0;
        boolean startFan = phase2Step == 1;
        boolean startBurst = phase2Step == 2;
        long volleyCooldown = startBurst ? BURST_SHOT_INTERVAL : (phase2 ? ACID_COOLDOWN_PHASE2 : ACID_COOLDOWN_PHASE1);

        if (requestAction(volleyCooldown, (currentRoom, spawnProjectile) -> {
            if (spawnProjectile == null) {
                return false;
            }
            acidVolleyCount++;
            if (startFan) {
                return fireFanAcid(player, spawnProjectile);
            }
            if (startBurst) {
                burstShotsRemaining = 2;
            }
            return firePredictedSingleAcid(player, spawnProjectile);
        })) {
            attackAnimActive = true;
            attackAnimationStart = now;
            attackAnimationEnd = now + ATTACK_ANIMATION_DURATION;
        }
    }

    private boolean firePredictedSingleAcid(Player player, Consumer<Projectile> spawnProjectile) {
        if (spawnProjectile == null || player == null || player.isDead()) {
            return false;
        }
        double startX = getCenterX();
        double startY = getCenterY();
        double dist = Math.hypot(player.getCenterX() - startX, player.getCenterY() - startY);
        double travelTicks = dist / ACID_PROJECTILE_SPEED;
        double leadX = Math.max(-MAX_AIM_LEAD_PIXELS,
                Math.min(MAX_AIM_LEAD_PIXELS, estPlayerVelX * travelTicks * 0.45));
        double leadY = Math.max(-MAX_AIM_LEAD_PIXELS,
                Math.min(MAX_AIM_LEAD_PIXELS, estPlayerVelY * travelTicks * 0.45));
        double dx = (player.getCenterX() + leadX) - startX;
        double dy = (player.getCenterY() + leadY) - startY;
        if (Math.hypot(dx, dy) < 1e-4) {
            dx = player.getCenterX() - startX;
            dy = player.getCenterY() - startY;
        }
        if (dx == 0 && dy == 0) {
            return false;
        }
        SoundService.play(SoundId.ENEMY_ACID_SPIT);
        spawnProjectile.accept(new Projectile(
                startX, startY, dx, dy,
                ACID_PROJECTILE_SPEED, getAcidDamage(), ACID_PROJECTILE_SIZE, Projectile.Kind.ACID));
        return true;
    }

    private boolean fireFanAcid(Player player, Consumer<Projectile> spawnProjectile) {
        double startX = getCenterX();
        double startY = getCenterY();
        double dx = player.getCenterX() - startX;
        double dy = player.getCenterY() - startY;
        if (dx == 0 && dy == 0) {
            return false;
        }
        SoundService.play(SoundId.ENEMY_ACID_SPIT);
        double baseAngle = Math.atan2(dy, dx);
        for (int offset = -2; offset <= 2; offset++) {
            double angle = baseAngle + offset * ACID_FAN_ANGLE_RAD;
            spawnProjectile.accept(new Projectile(
                    startX, startY,
                    Math.cos(angle), Math.sin(angle),
                    ACID_PROJECTILE_SPEED, getAcidDamage(), ACID_PROJECTILE_SIZE, Projectile.Kind.ACID));
        }
        return true;
    }

    @Override
    public void updateRoomEffects(Consumer<RoomEffect> spawnEffect) {
        if (spawnEffect == null || pendingEffects.isEmpty()) {
            return;
        }
        for (RoomEffect effect : pendingEffects) {
            spawnEffect.accept(effect);
        }
        pendingEffects.clear();
    }

    // =========================
    // NHẬN SÁT THƯƠNG
    // =========================

    @Override
    public void takeDamage(int damage) {

        if (damage <= 0 || isDead() || splitTriggered) {
            return;
        }

        super.takeDamage(damage);

        if (isDead()) {
            moving = false;
            explosionCharging = false;
            exploding = false;
            startDeathAnimation();
            SoundService.play(SoundId.BOSS_DEATH_ROAR);
            return;
        }

        // Kích hoạt tách đôi khi HP còn 30%
        if (getHp() <= DEFAULT_MAX_HP * SPLIT_HP_THRESHOLD) {
            splitTriggered = true;
            moving = false;
            SoundService.play(SoundId.ENEMY_SPLIT);
            SoundService.play(SoundId.BOSS2_ROAR);

            splitAnimationStart = System.nanoTime();
            splitAnimationEnd = splitAnimationStart + SPLIT_ANIMATION_DURATION;
        }
    }

    // =========================
    // HỖ TRỢ GAMEPANEL
    // =========================

    public int getAcidDamage() {
        return ACID_DAMAGE;
    }

    public double getExplosionRadius() {
        return EXPLOSION_RADIUS;
    }

    public boolean isExploding() {
        return exploding;
    }

    public boolean isExplosionCharging() {
        return !isDead() && !splitTriggered && explosionCharging;
    }

    public double getExplosionChargeProgress() {
        if (!explosionCharging) {
            return 0.0;
        }
        return Math.min(1.0, Math.max(0.0,
                (System.nanoTime() - explosionChargeStart) / (double) EXPLOSION_CHARGE_DURATION));
    }

    @Override
    public List<CombatTelegraph> getTelegraphs() {
        if (isDead() || splitTriggered) {
            return List.of();
        }
        List<CombatTelegraph> telegraphs = new ArrayList<>();
        if (isExplosionCharging()) {
            telegraphs.add(new CombatTelegraph.Circle(
                    getCenterX(),
                    getCenterY(),
                    EXPLOSION_RADIUS,
                    getExplosionChargeProgress(),
                    true
            ));
        }
        if (surgeWindup) {
            double progress = Math.min(1.0, Math.max(0.0,
                    (System.nanoTime() - surgeWindupStart) / (double) SURGE_WINDUP_NANOS));
            telegraphs.add(new CombatTelegraph.Line(
                    getCenterX(),
                    getCenterY(),
                    surgeDirX,
                    surgeDirY,
                    SURGE_TELEGRAPH_LENGTH,
                    SURGE_HALF_WIDTH,
                    progress
            ));
        }
        long now = System.nanoTime();
        for (MortarZone zone : activeMortars) {
            double progress = Math.min(1.0, Math.max(0.0,
                    (now - zone.startNanos()) / (double) Math.max(1L, zone.durationNanos())));
            telegraphs.add(new CombatTelegraph.Circle(
                    zone.x(),
                    zone.y(),
                    MORTAR_RADIUS,
                    progress,
                    true
            ));
        }
        return telegraphs;
    }

    public double getSplitHpThreshold() {
        return SPLIT_HP_THRESHOLD;
    }

    @Override
    public String getHealthBarTitle() {
        return isPhase2() ? DEFAULT_NAME + "  [ÁP SUẤT CAO]" : DEFAULT_NAME;
    }

    @Override
    public boolean isHealthBarEnraged() {
        return isPhase2();
    }

    @Override
    public double getHealthBarMarkerRatio() {
        return SPLIT_HP_THRESHOLD;
    }

    // Kiểm tra hoạt ảnh phân thân đã kết thúc
    public boolean isSplitAnimationFinished() {
        return splitTriggered && System.nanoTime() >= splitAnimationEnd;
    }

    @Override
    public boolean shouldReplace() {
        return isSplitAnimationFinished();
    }

    @Override
    public List<Boss2Minion> createReplacements(Room room) {
        List<Enemy> placed = new ArrayList<>();
        Boss2Minion left = createMinionAt(room, getX() - 12, getY() + 28, -1, placed);
        placed.add(left);
        Boss2Minion right = createMinionAt(room, getX() + 68, getY() + 28, 1, placed);
        return List.of(left, right);
    }

    @Override
    public List<Pickup> createDeathDrops(Room room) {
        return createFinalAk47Drop(this, room);
    }

    static List<Pickup> createFinalAk47Drop(Enemy source, Room room) {
        if (room == null) {
            return List.of();
        }
        boolean lastBoss2Entity = room.getEnemies().stream()
                .noneMatch(e -> e != source && (e instanceof Boss2 || e instanceof Boss2Minion));
        if (!lastBoss2Entity) {
            return List.of();
        }
        int propW = 48;
        int propH = 18;
        Point spot = room.findDropPosition(source.getCenterX(), source.getCenterY(), propW, propH, true);
        return List.of(new FirearmPickup(
                new RoomProp("/pickups/weapons/item_ak47.png", spot.x, spot.y, propW, propH, false),
                new Ak47(true)
        ));
    }

    private Boss2Minion createMinionAt(Room room, double spawnX, double spawnY, int flankSign, List<Enemy> placed) {
        Boss2Minion minion = new Boss2Minion(spawnX, spawnY, flankSign);
        if (room != null) {
            Point spot = room.findFreePosition(minion, spawnX, spawnY, placed);
            if (spot != null) {
                minion.setX(spot.x);
                minion.setY(spot.y);
            }
        }
        return minion;
    }

    // =========================
    // HỖ TRỢ ANIMATION
    // =========================

    public static final double ACID_PROJECTILE_SPEED = 5.5;
    public static final int ACID_PROJECTILE_SIZE = 12;

    @Override
    public boolean isWithinHitbox(Player player) {
        if (super.isWithinHitbox(player)) {
            return true;
        }
        Rectangle bodyBounds = new Rectangle(
                (int) Math.round(getX() + 14),
                (int) Math.round(getY() + 12),
                Math.max(1, getWidth() - 28),
                Math.max(1, getHeight() - 10)
        );
        return player != null && bodyBounds.intersects(player.getHurtBounds());
    }

    @Override
    public void onRoomEntered() {
        super.onRoomEntered();
        hasPrevPlayerPos = false;
        lastTrailPosition = null;
        clearTransientAttacks();
        pendingEffects.clear();
        if (!isDead()) {
            SoundService.play(SoundId.BOSS2_ROAR);
        }
    }

    @Override
    public String getSpriteKey() {
        return "boss2";
    }

    @Override
    public int getAnimFrameDurationMs(String state) {
        return switch (state) {
            case "run" -> 110;
            case "attack" -> 75;
            case "back_burst" -> 62;
            case "split" -> 100;
            case "hurt" -> 100;
            case "death" -> DEATH_FRAME_DURATION_MS;
            default -> 160;
        };
    }

    @Override
    public int resolveAnimFrameIndex(String state, int frameCount) {
        if (frameCount <= 1) {
            return 0;
        }
        if ("death".equals(state) && isDeathStarted()) {
            return resolveDeathFrameIndex(frameCount, DEATH_FRAME_DURATION_MS);
        }
        long startNanos;
        boolean hasStart;
        switch (state) {
            case "attack" -> {
                hasStart = attackAnimActive;
                startNanos = attackAnimationStart;
            }
            case "back_burst" -> {
                hasStart = exploding || explosionCharging;
                startNanos = exploding ? explosionStart : explosionChargeStart;
            }
            case "split" -> {
                hasStart = splitTriggered;
                startNanos = splitAnimationStart;
            }
            default -> {
                hasStart = false;
                startNanos = 0L;
            }
        }
        if (hasStart) {
            long elapsedMs = Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
            int frame = (int) (elapsedMs / Math.max(1, getAnimFrameDurationMs(state)));
            return Math.min(frame, frameCount - 1);
        }
        return super.resolveAnimFrameIndex(state, frameCount);
    }

    @Override
    public boolean isRemovable() {
        return isDeathAnimationFinished(DEATH_ANIMATION_DURATION, false);
    }

    @Override
    public String getAnimState() {

        long now = System.nanoTime();

        if (isDead()) {
            return "death";
        }

        if (splitTriggered && now - splitAnimationEnd < 0L) {
            return "split";
        }

        if (exploding || explosionCharging) {
            return "back_burst";
        }

        if (surgeWindup || (attackAnimActive && now - attackAnimationEnd < 0L)) {
            return "attack";
        }
        attackAnimActive = false;

        if (moving || surging) {
            return "run";
        }

        return "idle";
    }
}
