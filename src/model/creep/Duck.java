package model.creep;

import audio.SoundId;
import audio.SoundService;
import game.GameClock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import map.Room;
import model.Enemy;
import model.player.Player;

public class Duck extends Creep {

    private static final int MAX_HP = 10;
    private static final int SPEED = 2;
    private static final int DAMAGE = 12;
    private static final double DETECTION_RANGE = 320.0;
    private static final double HITBOX_RADIUS = 20.0;

    public enum State {
        IDLE,
        WALK,
        ATTACK,
        DEATH
    }

    private static final int MAX_DUCKS_PER_ROOM = 10;
    private static final Map<Room, Integer> ROOM_SPAWN_COUNTS = new WeakHashMap<>();

    // Đánh thường (cận chiến)
    private static final long ATTACK_DURATION_NANOS = 400_000_000L; // 4 frame * 100ms
    private static final long ATTACK_COOLDOWN_NANOS = 850_000_000L;

    // Hoạt ảnh chết & nhân đôi
    private static final int DEATH_FRAME_COUNT = 4;
    private static final long DEATH_FRAME_DURATION_NANOS = 100_000_000L;

    private State state = State.IDLE;
    private long attackStartTime;
    private boolean hasAttacked;
    private long lastAttackEndTime;
    private boolean hasDealtAttackDamage;

    private long deathStartTime = 0L;
    private boolean splitAnimationFinished = false;
    private boolean hasSplit = false;

    public Duck() {
        super("Duck", MAX_HP, SPEED, DAMAGE, DETECTION_RANGE, HITBOX_RADIUS);
        setWidth(46);
        setHeight(46);
    }

    @Override
    protected LootTier getLootTier() {
        return LootTier.NONE;
    }

    @Override
    public void takeDamage(int amount) {
        if (state == State.DEATH) return;
        super.takeDamage(amount);
        if (getHp() <= 0) {
            enterDeathState();
        }
    }

    private void enterDeathState() {
        if (state == State.DEATH) return;
        state = State.DEATH;
        deathStartTime = GameClock.nanos();
        SoundService.play(SoundId.ENEMY_DUCK_QUACK);
    }

    @Override
    public void updateBehavior(Player player, Room room) {
        if (room != null && !ROOM_SPAWN_COUNTS.containsKey(room)) {
            int initialCount = 0;
            if (room.getEnemies() != null) {
                for (Enemy e : room.getEnemies()) {
                    if (e instanceof Duck) initialCount++;
                }
            }
            ROOM_SPAWN_COUNTS.put(room, Math.max(1, initialCount));
        }

        long now = GameClock.nanos();

        // 1. Đang chết -> chạy hết 4 frame Death rồi báo hiệu nhân đôi
        if (state == State.DEATH) {
            if (now - deathStartTime >= DEATH_FRAME_COUNT * DEATH_FRAME_DURATION_NANOS) {
                splitAnimationFinished = true;
            }
            return;
        }

        if (player == null || player.isDead()) {
            state = State.IDLE;
            return;
        }

        if (isStaggered() || isInRoomEntryGrace()) {
            return;
        }

        double myCenterX = getX() + getWidth() / 2.0;
        double myCenterY = getY() + getHeight() / 2.0;
        double playerCenterX = player.getX() + player.getWidth() / 2.0;
        double playerCenterY = player.getY() + player.getHeight() / 2.0;
        double dx = playerCenterX - myCenterX;
        double dy = playerCenterY - myCenterY;
        double dist = Math.hypot(dx, dy);

        // 2. Đang đánh thường
        if (state == State.ATTACK) {
            long elapsed = now - attackStartTime;
            if (!hasDealtAttackDamage && elapsed >= ATTACK_DURATION_NANOS / 2) {
                attack(player);
                hasDealtAttackDamage = true;
            }
            if (elapsed >= ATTACK_DURATION_NANOS) {
                hasAttacked = true;
                lastAttackEndTime = now;
                state = State.IDLE;
            }
            return;
        }

        // 3. Ngoài tầm phát hiện -> đứng yên
        if (dist > getDetectionRange()) {
            state = State.IDLE;
            return;
        }

        if (dx != 0) setFacingX(dx);

        // 4. Đủ gần -> đánh thường
        if (isWithinHitbox(player)) {
            if (!hasAttacked || now - lastAttackEndTime >= ATTACK_COOLDOWN_NANOS) {
                state = State.ATTACK;
                attackStartTime = now;
                hasDealtAttackDamage = false;
                SoundService.play(SoundId.ENEMY_DUCK_QUACK);
            } else {
                state = State.IDLE;
            }
            return;
        }

        // 5. Đuổi theo Player
        if (dist == 0) {
            state = State.IDLE;
            return;
        }
        state = State.WALK;
        move(dx / dist, dy / dist, room);
    }

    public boolean isSplitAnimationFinished() {
        return splitAnimationFinished && !hasSplit;
    }

    @Override
    public boolean shouldReplace() {
        return isSplitAnimationFinished();
    }

    @Override
    public List<Duck> createReplacements(Room room) {
        return createSplitClones(room);
    }

    public List<Duck> createSplitClones(Room room) {
        hasSplit = true;
        List<Duck> clones = new ArrayList<>();
        if (room == null) return clones;

        int currentTotal = ROOM_SPAWN_COUNTS.getOrDefault(room, 1);
        int canSpawn = Math.min(2, MAX_DUCKS_PER_ROOM - currentTotal);
        if (canSpawn <= 0) return clones;


        for (int i = 0; i < canSpawn; i++) {
            double spawnX = getX() + (i == 0 ? -1 : 1) * (getWidth() / 2.0 + 2);
            double spawnY = getY();
            if (room.checkCollision(getMovementBounds(spawnX, spawnY))) {
                spawnX = getX();
            }
            Duck clone = new Duck();
            java.awt.Point position = room.findFreePosition(clone, spawnX, spawnY, clones);
            if (position == null) continue;
            clone.setX(position.x);
            clone.setY(position.y);
            clones.add(clone);
        }
        ROOM_SPAWN_COUNTS.put(room, currentTotal + clones.size());
        if (!clones.isEmpty()) {
            SoundService.play(SoundId.ENEMY_SPLIT);
        }
        return clones;
    }

    public boolean isDying() {
        return state == State.DEATH;
    }

    public int getDeathFrameIndex() {
        if (state != State.DEATH) return 0;
        long elapsed = Math.max(0L, GameClock.nanos() - deathStartTime);
        int idx = (int) (elapsed / DEATH_FRAME_DURATION_NANOS);
        return Math.min(idx, DEATH_FRAME_COUNT - 1);
    }

    @Override
    public boolean isRemovable() {
        if (!isDead()) {
            return false;
        }
        if (state != State.DEATH) {
            enterDeathState();
            return false;
        }
        return hasSplit;
    }

    @Override
    public String getSpriteKey() {
        return "duck";
    }

    @Override
    public String getAnimState() {
        return switch (state) {
            case WALK -> "walk";
            case ATTACK -> "attack";
            case DEATH -> "death";
            case IDLE -> "idle";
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
}
