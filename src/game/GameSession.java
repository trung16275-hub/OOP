package game;

import audio.SoundId;
import audio.SoundService;
import map.Direction;
import map.FloorTheme;
import map.MapGenerator;
import map.Room;
import map.TileType;
import map.WorldMap;
import model.Enemy;
import model.Projectile;
import model.RoomEffect;
import model.boss.Boss4;
import model.floor.FloorMechanic;
import model.note.EnemyNote;
import model.pickup.NotePickup;
import model.pickup.StartingLoadout;
import model.player.Player;

import java.awt.Color;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * Headless gameplay session orchestrating floor generation, player input,
 * movement, combat, floor mechanics, room transitions, and win/loss progression.
 */
public class GameSession {

    /** Canonical fixed simulation tick used by Swing and headless loops (60 Hz). */
    public static final double FIXED_STEP_SECONDS = 1.0 / 60.0;

    /**
     * Listener interface for presentation-layer reactions to simulation events.
     */
    public interface Callbacks {
        /** Shared no-op listener for headless runs and unit tests. */
        Callbacks NONE = new Callbacks() {};

        default void onThemeLoaded(FloorTheme theme, Color ambientDarkness) {}

        default void onFloorEntered(FloorTheme theme, int floorLevel) {}

        default void onRoomTransitionVfx() {}

        default void onClearRoomTransitionVfx() {}

        default void onStepVisuals(Room room, Player player, double dtSeconds) {}

        default long getPlayerDeathDurationMs(Player player) {
            return 900L;
        }

        default void onGameOver() {}

        default void onGameOver(RunSummary summary) {
            onGameOver();
        }

        default void onGameWin() {}

        default void onGameWin(RunSummary summary) {
            onGameWin();
        }
    }

    private final GameClock clock = new GameClock();
    private final MapGenerator mapGenerator;
    private final GameInput input;
    private final Callbacks callbacks;

    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<Projectile> enemyProjectiles = new ArrayList<>();
    private final List<RoomEffect> roomEffects = new ArrayList<>();

    private Player player;
    private long playerDeathStartNanos;
    private boolean playerDeathStarted;
    private WorldMap worldMap;
    private Room room;
    private int currentFloor;
    private EnemyNote openNote;
    private boolean paused;
    private boolean ended;
    private int enemiesDefeated;
    private double runElapsedSeconds;
    private long portalArmedAtNanos;

    /**
     * Creates a new gameplay session with a fresh random {@link MapGenerator}.
     *
     * @param input     input source polled once per simulation step
     * @param callbacks presentation callback handler (falls back to {@link Callbacks#NONE} if {@code null})
     */
    public GameSession(GameInput input, Callbacks callbacks) {
        this(input, new MapGenerator(), callbacks);
    }

    /**
     * Creates a new gameplay session using the supplied map generator (useful for seeded testing).
     *
     * @param input        input source polled once per simulation step
     * @param mapGenerator generator used to build floors
     * @param callbacks    presentation callback handler (falls back to {@link Callbacks#NONE} if {@code null})
     */
    public GameSession(GameInput input, MapGenerator mapGenerator, Callbacks callbacks) {
        this.input = Objects.requireNonNull(input, "input");
        this.mapGenerator = Objects.requireNonNull(mapGenerator, "mapGenerator");
        this.callbacks = callbacks != null ? callbacks : Callbacks.NONE;
        initNewGame();
    }

    /**
     * Resets session state back to Floor 1 with a new player and freshly generated map.
     */
    public final void initNewGame() {
        GameClock.bind(clock);
        clock.reset();
        input.reset();
        SoundService.stopAllSfxLoops();
        clearRoomProjectilesAndEffects();
        callbacks.onClearRoomTransitionVfx();
        this.currentFloor = FloorTheme.LEVEL_0_LOBBY.getFloorLevel();
        this.openNote = null;
        this.paused = false;
        this.ended = false;
        this.enemiesDefeated = 0;
        this.runElapsedSeconds = 0.0;
        this.portalArmedAtNanos = 0L;

        this.player = new Player();
        this.playerDeathStartNanos = 0L;
        this.playerDeathStarted = false;
        createFloor();
    }

    /**
     * Advances the gameplay simulation by {@code rawDtSeconds} (clamped to
     * {@link GameClock#MAX_STEP_SECONDS}). Does nothing once ended.
     *
     * @param rawDtSeconds elapsed frame/tick time in seconds
     */
    public void step(double rawDtSeconds) {
        if (ended) {
            return;
        }
        GameClock.bind(clock);
        FloorMechanic mechanic = worldMap.getMechanic();
        double clampedDt = (Double.isFinite(rawDtSeconds) && rawDtSeconds > 0.0)
                ? Math.min(rawDtSeconds, GameClock.MAX_STEP_SECONDS)
                : 0.0;

        if (mechanic.isHandlingDeath()) {
            paused = false;
            if (clampedDt > 0.0 && mechanic.advanceDeathHandling(clampedDt)) {
                endGame();
            }
            return;
        }

        if (input.consumeMutePress()) {
            if (!SoundService.get().toggleMute()) {
                SoundService.play(SoundId.UI_CLICK);
            }
        }

        boolean escapePressed = input.consumeCloseNotePress();
        if (openNote != null) {
            handleOpenNoteStep(mechanic, escapePressed);
            return;
        }

        if (escapePressed && !player.isDead()) {
            setPaused(!paused);
            SoundService.play(SoundId.UI_CLICK);
        }

        if (paused) {
            SoundService.stopLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
            drainGameplayInputsWhilePaused();
            return;
        }

        double dt = clock.advance(rawDtSeconds);
        if (dt <= 0.0) {
            SoundService.stopLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
            return;
        }

        if (!player.isDead()) {
            runElapsedSeconds += dt;
            mechanic.update(worldMap, player, dt);
            if (player.isDead()) {
                closeOpenNoteSilently();
            }
            if (stopForFloorDanger()) {
                closeOpenNoteSilently();
                return;
            }
            updateState();
            if (ended || mechanic.isHandlingDeath()) {
                return;
            }
        }

        callbacks.onStepVisuals(room, player, dt);

        if (player.isDead()) {
            SoundService.stopAllSfxLoops();
            if (!playerDeathStarted) {
                playerDeathStartNanos = GameClock.nanos();
                playerDeathStarted = true;
            }
            if (getPlayerDeathElapsedMs() >= callbacks.getPlayerDeathDurationMs(player)) {
                endGame();
            }
        }
    }

    private void handleOpenNoteStep(FloorMechanic mechanic, boolean closeNote) {
        SoundService.stopLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
        boolean toggleNote = input.consumePickupPress();
        input.consumeDashPress();
        input.consumeWeaponSwitchPress();
        input.consumeReloadPress();
        input.consumeStrugglePress();
        if (mechanic.shouldInterruptNote() || player.isDead()) {
            closeOpenNoteSilently();
            return;
        }
        if (closeNote || toggleNote) {
            closeOpenNoteSilently();
            player.startInteractAnimation();
            SoundService.play(SoundId.INTERACT_NOTE_OPEN);
        }
    }

    private void drainGameplayInputsWhilePaused() {
        input.consumeDashPress();
        input.consumeWeaponSwitchPress();
        input.consumeWeaponSlotPress();
        input.consumeReloadPress();
        input.consumePickupPress();
        input.consumeStrugglePress();
    }

    /** Toggles in-game pause if the session is actively running and no note is open. */
    public void setPaused(boolean paused) {
        if (ended && paused) {
            return;
        }
        this.paused = paused;
        clock.setPaused(paused || openNote != null);
        input.reset();
        SoundService.stopLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
    }

    public boolean isPaused() {
        return paused;
    }

    private void openNote(EnemyNote note) {
        if (note == null) {
            return;
        }
        this.openNote = note;
        clock.setPaused(true);
        SoundService.stopLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
    }

    private void closeOpenNoteSilently() {
        if (openNote != null) {
            openNote = null;
            clock.setPaused(paused);
        }
    }

    private boolean stopForFloorDanger() {
        if (!worldMap.getMechanic().checkImmediateDanger(worldMap, room, player)) {
            return false;
        }
        SoundService.stopAllSfxLoops();
        return true;
    }

    private void updateState() {
        room.resolveCombatantOverlaps();

        int requestedSlot = input.consumeWeaponSlotPress();
        if (requestedSlot > 0) {
            player.equipWeaponSlot(requestedSlot);
        } else if (input.consumeWeaponSwitchPress()) {
            player.toggleWeapon();
        }
        if (player.getCurrentWeapon() != null) {
            player.getCurrentWeapon().update();
        }
        if (input.consumeReloadPress() && !player.isDashing() && !player.isMovementLocked()
                && player.getCurrentWeapon() != null) {
            if (player.getCurrentWeapon().startReload()) {
                player.stopAttackAnimation();
            }
        }

        double moveX = 0;
        double moveY = 0;
        if (input.isUpPressed()) moveY -= 1;
        if (input.isDownPressed()) moveY += 1;
        if (input.isLeftPressed()) moveX -= 1;
        if (input.isRightPressed()) moveX += 1;

        if (moveX != 0 && moveY != 0) {
            moveX *= 0.7071;
            moveY *= 0.7071;
        }

        if (input.consumeDashPress()) {
            player.startDash(moveX, moveY);
        }

        if (player.isDashing()) {
            player.setAimDirection(player.getDashDirectionX(), player.getDashDirectionY());
            player.setFlashlightDirection(player.getDashDirectionX(), player.getDashDirectionY());
        } else if (moveX != 0 || moveY != 0) {
            player.setAimDirection(moveX, moveY);
            player.setFlashlightDirection(moveX, moveY);
        }

        double previousX = player.getX();
        double previousY = player.getY();
        player.updateMovement(moveX, moveY, room);
        if (stopForFloorDanger()) {
            return;
        }

        boolean pickupPressed = input.consumePickupPress();
        boolean strugglePressed = input.consumeStrugglePress();
        boolean canUseWhileGrabbed = player.isGrabbed()
                && player.getCurrentWeapon() != null
                && player.getCurrentWeapon().canUseWhileGrabbed();
        if (player.isGrabbed()) {
            boolean usedItem = canUseWhileGrabbed && input.isAttackPressed();
            if (!usedItem && (strugglePressed || pickupPressed) && room.getEnemies() != null) {
                for (Enemy enemy : room.getEnemies()) {
                    if (enemy instanceof Boss4 boss4 && boss4.isGrabbingPlayer()) {
                        boss4.onPlayerStruggle(player);
                    }
                }
            }
            pickupPressed = false;
        }

        if (pickupPressed && !worldMap.getMechanic().tryInteract(worldMap, player)) {
            if (worldMap.tryUnlockBossRoom(player.getMovementBounds())) {
                SoundService.play(SoundId.WORLD_DOOR_UNLOCK);
            } else {
                String noteId = room.findNearbyEnemyNote(player.getMovementBounds());
                if (noteId != null) {
                    EnemyNote found = EnemyNote.find(noteId);
                    if (found != null) {
                        SoundService.play(SoundId.INTERACT_NOTE_OPEN);
                        openNote(found);
                        return;
                    }
                }
                if (room.collectNearestPickup(player, player.getMutableWeapons()) instanceof NotePickup note) {
                    EnemyNote found = EnemyNote.find(note.noteId());
                    if (found != null) {
                        openNote(found);
                        return;
                    }
                }
            }
            if (player.isDead()) {
                return;
            }
        }

        double movedX = player.getX() - previousX;
        double movedY = player.getY() - previousY;
        player.setMoving(movedX != 0 || movedY != 0);
        if (player.isMoving() && !player.isDashing() && !player.isDead() && !player.isMovementLocked()) {
            SoundService.playLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
        } else {
            SoundService.stopLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
        }

        if (player.isDashing() || (player.isMovementLocked() && !canUseWhileGrabbed)) {
            player.stopAttackAnimation();
        } else if (input.isAttackPressed()) {
            player.requestWeaponAttack();
        }

        player.updateAction(room, projectiles::add);
        updateProjectiles();
        if (room.getEnemies() != null) {
            room.getEnemies().forEach(enemy -> enemy.applyKnockback(room));
        }

        handleDoorTransition(previousX, previousY);
        updateEnemies();
        if (player.isDead()) {
            return;
        }

        updateEnemyProjectiles();
        updateRoomEffects();
        player.applyKnockback(room);
        if (stopForFloorDanger()) {
            return;
        }

        updateRoomClearAndBossPortal();
        checkFloorTransition();
    }

    private void handleDoorTransition(double previousX, double previousY) {
        Direction doorDir = room.checkDoorTrigger(player.getMovementBounds());
        if (doorDir == null) {
            return;
        }
        Room destination = worldMap.getRoom(room.getGridX() + doorDir.getDx(), room.getGridY() + doorDir.getDy());
        boolean canEnter = destination != null
                && worldMap.getMechanic().canEnterRoom(destination, doorDir, player);
        if (!canEnter) {
            player.setX(previousX);
            player.setY(previousY);
            player.syncFlashlightPosition();
            return;
        }
        Room nextRoom = worldMap.moveTo(doorDir);
        if (nextRoom != room) {
            this.room = nextRoom;
            this.room.setPlayer(player);
            this.room.setVisited(true);
            Point spawnPos = nextRoom.getDoorSpawnPosition(doorDir);
            player.setX(spawnPos.x);
            player.setY(spawnPos.y);
            player.syncFlashlightPosition();
            clearRoomProjectilesAndEffects();
            room.getEnemies().forEach(Enemy::onRoomEntered);
            callbacks.onRoomTransitionVfx();
            SoundService.play(SoundId.WORLD_VHS_TRANSITION);
            updateRoomAmbientOverlay();
        }
    }

    private void updateEnemies() {
        List<Enemy> enemies = room.getEnemies();
        if (enemies == null) {
            return;
        }
        Iterator<Enemy> enemyIterator = enemies.iterator();
        while (enemyIterator.hasNext()) {
            Enemy enemy = enemyIterator.next();
            if (enemy.isRemovable()) {
                room.getPickups().addAll(enemy.createDeathDrops(room));
                enemyIterator.remove();
                enemiesDefeated++;
            }
        }

        boolean suppressAmbush = worldMap.getMechanic().suppressesAmbushEnemies(room);
        List<Enemy> enemiesToReplace = new ArrayList<>();
        for (Enemy e : enemies) {
            e.setAmbushSuppressed(suppressAmbush);
            if (e.isStunned()) {
                continue;
            }
            e.updateBehavior(player, room);
            if (player.isDead()) {
                return;
            }
            e.updateAction(room, enemyProjectiles::add);
            if (e.shouldReplace()) {
                enemiesToReplace.add(e);
            } else {
                e.updateRoomEffects(roomEffects::add);
            }
        }

        for (Enemy enemy : enemiesToReplace) {
            enemies.remove(enemy);
            enemies.addAll(enemy.createReplacements(room));
        }
    }

    private void updateRoomClearAndBossPortal() {
        if (room == null) {
            return;
        }
        if (room.getEnemies().isEmpty()) {
            boolean wasCleared = room.isCleared();
            room.setCleared(true);
            room.openDoors();
            if (!wasCleared) {
                roomEffects.clear();
                enemyProjectiles.clear();
                SoundService.play(SoundId.WORLD_DOOR_UNLOCK);
            }
        }
        if (room.getRoomType() == Room.RoomType.BOSS
                && room.getEnemies().isEmpty() && !worldMap.isFloorCleared()) {
            room.spawnPortal();
            worldMap.setFloorCleared(true);
            portalArmedAtNanos = GameClock.nanos() + TimeUnit.MILLISECONDS.toNanos(1300);
            SoundService.setOverlayAmbient(null);
            SoundService.play(SoundId.WORLD_PORTAL_SPAWN);
        }
    }

    private void checkFloorTransition() {
        if (!worldMap.isFloorCleared()) {
            return;
        }
        if (portalArmedAtNanos != 0L && GameClock.nanos() < portalArmedAtNanos) {
            return;
        }
        int tileX = (int) player.getCenterX() / Room.TILE_SIZE;
        int tileY = (int) player.getCenterY() / Room.TILE_SIZE;
        if (room.getTile(tileX, tileY) != TileType.PORTAL) {
            return;
        }
        portalArmedAtNanos = 0L;
        SoundService.play(SoundId.WORLD_PORTAL_WARP);
        if (currentFloor < FloorTheme.LEVEL_3_OFFICE.getFloorLevel()) {
            currentFloor++;
            player.resetTransientStates();
            createFloor();
            callbacks.onRoomTransitionVfx();
        } else {
            winGame();
        }
    }

    private void createFloor() {
        if (worldMap != null && player != null) {
            worldMap.getMechanic().onFloorExit(player);
        }
        clearRoomProjectilesAndEffects();
        portalArmedAtNanos = 0L;
        worldMap = mapGenerator.generateFloor(currentFloor, 8);
        room = worldMap.getSpawnRoom();
        if (room != null) {
            room.setPlayer(player);
        }
        callbacks.onThemeLoaded(worldMap.getTheme(), worldMap.getTheme().getAmbientDarkness());
        callbacks.onFloorEntered(worldMap.getTheme(), currentFloor);
        updateFloorAmbient();
        updateRoomAmbientOverlay();

        if (room != null) {
            room.setVisited(true);
            Point spawnCenter = room.getCenterSpawnPosition(player.getWidth(), player.getHeight());
            player.setX(spawnCenter.x);
            player.setY(spawnCenter.y);
            player.syncFlashlightPosition();
            if (worldMap.getMechanic().spawnsFloorLoadout()) {
                room.getPickups().addAll(
                        StartingLoadout.createFloorLoadout(player, player.getMutableWeapons(), currentFloor));
            }
        }
    }

    private void clearRoomProjectilesAndEffects() {
        projectiles.clear();
        enemyProjectiles.clear();
        roomEffects.clear();
        if (player != null) {
            player.getMovementEffects().clear();
        }
    }

    private void updateEnemyProjectiles() {
        Iterator<Projectile> iterator = enemyProjectiles.iterator();
        while (iterator.hasNext()) {
            Projectile projectile = iterator.next();
            projectile.update(room);
            if (projectile.hits(player)) {
                projectile.hitPlayer(player);
            }
            if (!projectile.isActive()) {
                iterator.remove();
            }
        }
    }

    private void updateRoomEffects() {
        Iterator<RoomEffect> iterator = roomEffects.iterator();
        while (iterator.hasNext()) {
            RoomEffect effect = iterator.next();
            effect.update(player);
            if (effect.isExpired()) {
                iterator.remove();
            }
        }
    }

    private void updateProjectiles() {
        if (room == null || room.getEnemies() == null) {
            return;
        }
        Iterator<Projectile> iterator = projectiles.iterator();
        while (iterator.hasNext()) {
            Projectile projectile = iterator.next();
            projectile.update(room);
            for (Enemy e : room.getEnemies()) {
                if (e != null && !e.isDead() && projectile.isActive() && projectile.hits(e)) {
                    projectile.hitCombatant(e);
                    break;
                }
            }
            if (!projectile.isActive()) {
                iterator.remove();
            }
        }
    }

    private void updateFloorAmbient() {
        if (worldMap == null) {
            return;
        }
        SoundId floorAmbient = switch (worldMap.getTheme()) {
            case LEVEL_0_LOBBY -> SoundId.AMBIENT_FLOOR_1;
            case LEVEL_2_PIPEDREAM -> SoundId.AMBIENT_FLOOR_2;
            case LEVEL_3_OFFICE -> SoundId.AMBIENT_FLOOR_3;
        };
        SoundService.setAmbient(floorAmbient);
    }

    private void updateRoomAmbientOverlay() {
        if (room != null && room.getRoomType() == Room.RoomType.BOSS && !room.getEnemies().isEmpty()) {
            SoundService.setOverlayAmbient(SoundId.AMBIENT_BOSS_TENSION);
        } else {
            SoundService.setOverlayAmbient(null);
        }
    }

    public RunSummary createRunSummary(boolean won) {
        return new RunSummary(currentFloor, enemiesDefeated, runElapsedSeconds, won);
    }

    private void endGame() {
        if (ended) {
            return;
        }
        ended = true;
        SoundService.stopAllSfxLoops();
        callbacks.onGameOver(createRunSummary(false));
    }

    private void winGame() {
        if (ended) {
            return;
        }
        ended = true;
        SoundService.stopAllSfxLoops();
        callbacks.onGameWin(createRunSummary(true));
    }

    /** Stops audio loops and restores the default fallback clock when disposing this session. */
    public void dispose() {
        ended = true;
        SoundService.stopAllSfxLoops();
        GameClock.useSystemClock();
    }

    public GameClock getClock() {
        return clock;
    }

    public Player getPlayer() {
        return player;
    }

    public WorldMap getWorldMap() {
        return worldMap;
    }

    public Room getRoom() {
        return room;
    }

    public int getCurrentFloor() {
        return currentFloor;
    }

    public EnemyNote getOpenNote() {
        return openNote;
    }

    public List<Projectile> getProjectiles() {
        return Collections.unmodifiableList(projectiles);
    }

    public List<Projectile> getEnemyProjectiles() {
        return Collections.unmodifiableList(enemyProjectiles);
    }

    public List<RoomEffect> getRoomEffects() {
        return Collections.unmodifiableList(roomEffects);
    }

    public long getPlayerDeathElapsedMs() {
        return !playerDeathStarted ? 0L : TimeUnit.NANOSECONDS.toMillis(GameClock.nanos() - playerDeathStartNanos);
    }

    public boolean isEnded() {
        return ended;
    }
}
