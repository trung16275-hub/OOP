package screens;
import model.weapon.AlmondWater;
import audio.SoundId;
import audio.SoundService;
import game.MainGame;
import game.DarknessController;
import game.DarknessState;
import game.StartingLoadout;
import game.SteamHazard;
import game.SteamState;
import map.Direction;
import map.FloorTheme;
import map.MapGenerator;
import map.Room;
import map.TileType;
import map.WorldMap;
import model.Enemy;
import model.Projectile;
import model.RoomEffect;
import model.weapon.Weapon;
import model.weapon.firearm.Firearm;
import model.weapon.firearm.Pistol;
import model.creep.Deathmoth;
import model.creep.Howler;
import screens.input.KeyHandler;
import screens.lighting.*;

import java.awt.*;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.swing.*;
import model.pickup.NotePickup;
import model.player.Player;
public class GamePanel extends JPanel implements Runnable {
    private MainGame mainFrame;
    private Thread gameThread;
    private volatile boolean isRunning;
    private final Object stateLock = new Object();

    // Entities
    private Player player;
    private long playerDeathStartNanos;

    // Weapons
    private List<Weapon> weapons;
    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<Projectile> enemyProjectiles = new ArrayList<>();
    private final List<RoomEffect> roomEffects = new ArrayList<>();

    // Map System
    private MapGenerator mapGenerator;
    private WorldMap worldMap;
    private Room room;
    private int currentFloor;
    private static final long INFECTION_INTERVAL_NANOS = TimeUnit.SECONDS.toNanos(2);
    private long lastInfectionTickNanos;
    private static final long STEAM_SCREEN_RECOVERY_NANOS = TimeUnit.SECONDS.toNanos(3);
    private long lastSteamUpdateNanos;
    private long lastSteamExposureNanos;

    // Key Handling
    private KeyHandler keyH = new KeyHandler();

    // Renderer
    private GameRenderer renderer;
    private EnemyNote openNote;
    private final DarknessController darkness = new DarknessController();
    private long lastUpdateNanos;

    public GamePanel(MainGame mainFrame) {
        setPreferredSize(new Dimension(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT));
        this.mainFrame = mainFrame;
        this.renderer = new GameRenderer();
        this.mapGenerator = new MapGenerator();
        this.addKeyListener(keyH);

        setFocusable(true);
        // Khởi tạo nhân vật, tải file map, load hội thoại cốt truyện đầu game ở đây
        initNewGame();
    }

    public void initNewGame() {
        lastUpdateNanos = 0;
        SoundService.stopAllSfxLoops();
        clearRoomProjectilesAndEffects();
        renderer.clearRoomTransitionVfx();
        this.currentFloor = FloorTheme.LEVEL_0_LOBBY.getFloorLevel();
        this.openNote = null;

        this.player = new Player();
        this.playerDeathStartNanos = 0;
        this.weapons = new ArrayList<>();
        createFloor();
<<<<<<< HEAD

        if (room != null) {
            room.getPickups().addAll(StartingLoadout.createSpawnPickups(player));
        }

        // Thêm bình Almond Water (5 lần dùng) vào danh sách vũ khí để test
        AlmondWater almondWater = new AlmondWater(5);
        this.weapons.add(almondWater);
        // Bỏ comment dòng dưới nếu muốn nhân vật cầm sẵn ngay lúc mới vào game:
        // player.equip(almondWater);

=======
>>>>>>> 2cae0676ba8f7aab9ffedd130d3079deb97345e8
    }

    private void toggleWeapon() {
        if (weapons.size() < 2) {
            return;
        }
        int currentIndex = weapons.indexOf(player.getCurrentWeapon());
        player.equip(weapons.get((currentIndex + 1) % weapons.size()));
        player.stopAttackAnimation();
        SoundService.play(SoundId.WEAPON_SWAP);
    }

    public void startGameLoop() {
        isRunning = true;
        gameThread = new Thread(this);
        gameThread.start();
    }

    @Override
    public void run() {
        // Vòng lặp game (Game Loop)
        while (isRunning) {
            update(); // Cập nhật logic (tọa độ, máu, va chạm)
            repaint(); // Vẽ lại mọi thứ ra màn hình

            try {
                Thread.sleep(16); // Giới hạn tốc độ khung hình (khoảng 60 FPS)
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
    }

    private void update() {
        synchronized (stateLock) {
            long now = System.nanoTime();
            double seconds = lastUpdateNanos == 0 ? 0 : (now - lastUpdateNanos) / 1_000_000_000.0;
            lastUpdateNanos = now;
            if (darkness.isJumpscare()) {
                if (darkness.updateJumpscare(seconds)) endGame();
                return;
            }
            updateFloorInfection(now);
            updateSteamHazards(now);
            if (keyH.consumeMutePress()) {
                if (!SoundService.get().toggleMute()) {
                    SoundService.play(SoundId.UI_CLICK);
                }
            }
            boolean closeNote = keyH.consumeCloseNotePress();
            if (!player.isDead()) {
                DarknessState previous = darkness.getState();
                darkness.update(worldMap, player, seconds);
                // Đóng note ngay khi đèn bắt đầu nhấp nháy để người chơi kịp chạy.
                if (openNote != null && previous != DarknessState.WARNING
                        && darkness.getState() == DarknessState.WARNING) {
                    keyH.consumePickupPress();
                    openNote = null;
                }
                if (previous != DarknessState.DARKNESS && stopForDarknessDeath()) {
                    openNote = null;
                    return;
                }
            }
            if (openNote != null) {
                SoundService.stopLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
                boolean toggleNote = keyH.consumePickupPress();
                keyH.consumeDashPress();
                keyH.consumeWeaponSwitchPress();
                if (closeNote || toggleNote) {
                    openNote = null;
                    player.startInteractAnimation();
                    SoundService.play(SoundId.INTERACT_NOTE_OPEN);
                }
                return;
            }
            renderer.updateVfx(0.016);
            if (!player.isDead()) {
                updateState();
                if (darkness.isJumpscare()) return;
            }
            if (player.isDead()) {
                SoundService.stopAllSfxLoops();
                if (playerDeathStartNanos == 0) {
                    playerDeathStartNanos = System.nanoTime();
                }
                if (getPlayerDeathElapsedMs() >= renderer.getPlayerDeathDurationMs(player)) {
                    endGame();
                }
            }
        }
    }

    private boolean stopForDarknessDeath() {
        if (!darkness.checkDarknessDeath(currentFloor, room, player)) return false;
        SoundService.stopAllSfxLoops();
        return true;
    }

    private void updateFloorInfection(long now) {
        if (currentFloor != FloorTheme.LEVEL_2_PIPEDREAM.getFloorLevel() || player.isDead()) return;
        if (lastInfectionTickNanos == 0) {
            lastInfectionTickNanos = now;
            return;
        }

        // Tính theo thời gian ở tầng, kể cả khi đang đứng yên hoặc đọc note.
        long ticks = (now - lastInfectionTickNanos) / INFECTION_INTERVAL_NANOS;
        if (ticks > 0) {
            player.changeInfection((int) Math.min(100, ticks));
            lastInfectionTickNanos += ticks * INFECTION_INTERVAL_NANOS;
        }
    }

    private void updateSteamHazards(long now) {
        if (currentFloor != FloorTheme.LEVEL_2_PIPEDREAM.getFloorLevel() || player.isDead()) return;
        double seconds = lastSteamUpdateNanos == 0 ? 0 : (now - lastSteamUpdateNanos) / 1_000_000_000.0;
        lastSteamUpdateNanos = now;
        // Các phòng khác vẫn chạy chu kỳ, nhưng chỉ phòng hiện tại có thể gây sát thương.
        for (Room floorRoom : worldMap.getRooms()) {
            Player occupant = floorRoom == room ? player : null;
            for (SteamHazard hazard : floorRoom.getSteamHazards()) {
                SteamState previous = hazard.getState();
                if (hazard.update(seconds, occupant)) {
                    lastSteamExposureNanos = now;
                }
                if (occupant != null && previous == SteamState.NORMAL && hazard.getState() == SteamState.WARNING) {
                    SoundService.play(SoundId.ENEMY_ACID_SIZZLE);
                }
            }
        }
        if (player.isDead()) openNote = null;
    }

    private float getSteamBlurStrength(long now) {
        if (lastSteamExposureNanos == 0) return 0;
        float elapsed = (float) (now - lastSteamExposureNanos) / STEAM_SCREEN_RECOVERY_NANOS;
        return Math.max(0, 1 - elapsed);
    }

    private long getPlayerDeathElapsedMs() {
        return playerDeathStartNanos == 0 ? 0
                : TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - playerDeathStartNanos);
    }

    private void updateState() {
        room.resolveCombatantOverlaps();
        // Cập nhật trạng thái quái vật, nhân vật di chuyển

        //1. Cập nhật nhân vật
        if (keyH.consumeWeaponSwitchPress()) {
            toggleWeapon();
        }

        double moveX = 0;
        double moveY = 0;

        if (keyH.upPressed)    moveY -=1;
        if (keyH.downPressed)  moveY +=1;
        if (keyH.leftPressed)  moveX -=1;
        if (keyH.rightPressed) moveX +=1;

        if (moveX != 0 && moveY !=0) {
            moveX *= 0.7071;
            moveY *= 0.7071;
        }

        if (keyH.consumeDashPress()) {
            player.startDash(moveX, moveY);
        }

        if (player.isDashing()) {
            player.setFlashlightDirection(player.getDashDirectionX(), player.getDashDirectionY());
        } else if (moveX != 0 || moveY != 0) {
            player.setFlashlightDirection(moveX, moveY);
        }

        double previousX = player.getX();
        double previousY = player.getY();
        player.updateMovement(moveX, moveY, room);
        if (stopForDarknessDeath()) return;
        if (keyH.consumePickupPress()) {
            if (worldMap.tryUnlockBossRoom(player.getMovementBounds())) {
                SoundService.play(SoundId.WORLD_DOOR_UNLOCK);
            } else {
                String noteId = room.findNearbyEnemyNote(player.getMovementBounds());
                if (noteId != null) {
                    openNote = EnemyNote.find(noteId);
                    if (openNote != null) {
                        SoundService.play(SoundId.INTERACT_NOTE_OPEN);
                        SoundService.stopLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
                        return;
                    }
                }
                if (room.collectNearestPickup(player, weapons) instanceof NotePickup note) {
                    openNote = EnemyNote.find(note.noteId());
                    if (openNote != null) {
                        SoundService.stopLoop(SoundId.PLAYER_FOOTSTEP_LOOP);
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
        if (movedX != 0) {
            // Chỉ đổi hướng ngắm khi nhân vật thực sự di chuyển ngang, không phải khi bị tường chặn.
            player.setAimDirection(movedX, 0);
            player.setFacingLeft(movedX < 0);
        }

        // Fire input is processed independently of movement collision, so touching a wall does not block shooting.
        if (player.isDashing() || player.isMovementLocked()) {
            player.stopAttackAnimation();
        } else if (keyH.spacePressed) {
            player.requestWeaponAttack();
        }

        player.updateAction(room, projectiles::add);
        updateProjectiles();
        if (room.getEnemies() != null) {
            room.getEnemies().forEach(enemy -> enemy.applyKnockback(room));
        }

        // 2. Kiểm tra chuyển phòng
        Direction doorDir = room.checkDoorTrigger(player.getMovementBounds());
        if (doorDir != null) {
            Room destination = worldMap.getRoom(room.getGridX() + doorDir.getDx(), room.getGridY() + doorDir.getDy());
            boolean canEnter = destination != null
                    && (currentFloor != 1 || darkness.canEnter(destination, doorDir, player));
            if (!canEnter) {
                player.setX(previousX);
                player.setY(previousY);
                player.syncFlashlightPosition();
            }
            Room nextRoom = canEnter ? worldMap.moveTo(doorDir) : room;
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
                renderer.triggerRoomTransitionVfx();
                SoundService.play(SoundId.WORLD_VHS_TRANSITION);
                updateRoomAmbientOverlay();
            }
        }


        //3. Cập nhật Enemy
        if (room.getEnemies() != null) {
            List<Enemy> enemies = room.getEnemies();
            enemies.removeIf(Enemy::isRemovable);

            DarknessState darknessState = darkness.getState();
            boolean stunHowlers = darkness.applies(currentFloor, room)
                    && (darknessState == DarknessState.WARNING || darknessState == DarknessState.DARKNESS);
            List<Enemy> enemiesToReplace = new ArrayList<>();
            for (Enemy e : enemies) {
                if (e instanceof Howler howler && howler.isKeyAmbush()) {
                    howler.setDarknessStunned(stunHowlers);
                }
                e.updateBehavior(player, room);
                // Deathmoth tạo đạn bụi độc
if (e instanceof Deathmoth deathmoth) {

    Projectile projectile =
            deathmoth.consumePendingProjectile();

    if (projectile != null) {
        enemyProjectiles.add(projectile);
    }
}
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

        updateEnemyProjectiles();
        updateRoomEffects();
        player.applyKnockback(room);
        if (stopForDarknessDeath()) return;

        //4. Cap nhat phong
        if (room != null) {
            if (room.getEnemies().isEmpty()) {
                boolean wasCleared = room.isCleared();
                room.setCleared(true);
                room.openDoors();
                if (!wasCleared) {
                    SoundService.play(SoundId.WORLD_DOOR_UNLOCK);
                }
            }
            if (room.getRoomType() == Room.RoomType.BOSS &&
                    room.getEnemies().isEmpty() && !worldMap.isFloorCleared()) {
                room.spawnPortal();
                worldMap.setFloorCleared(true);
                SoundService.setOverlayAmbient(null);
                SoundService.play(SoundId.WORLD_PORTAL_SPAWN);
            }
        }

        //5. Cap nhat chuyen floor
        if (worldMap.isFloorCleared()) {
            Rectangle bound = player.getMovementBounds();
            if (room.getTile((int)player.getCenterX() / Room.TILE_SIZE,
                    (int) player.getCenterY() / Room.TILE_SIZE)  == TileType.PORTAL) {
                SoundService.play(SoundId.WORLD_PORTAL_WARP);
                if (currentFloor < FloorTheme.LEVEL_3_OFFICE.getFloorLevel()) {
                    currentFloor++;
                    if (currentFloor == FloorTheme.LEVEL_2_PIPEDREAM.getFloorLevel()) {
                        weapons.clear();
                        player.equip(null);
                        player.stopAttackAnimation();
                    } else if (currentFloor == FloorTheme.LEVEL_3_OFFICE.getFloorLevel()) {
                        weapons.removeIf(Pistol.class::isInstance);
                        player.equip(weapons.isEmpty() ? null : weapons.get(0));
                        player.stopAttackAnimation();
                    }
                    createFloor();
                    renderer.triggerRoomTransitionVfx();
                } else {
                    winGame();
                    return;
                }
            }
        }

        //update light system
        renderer.getLightSystem().update(room, player, 0.016);

    }

    private void createFloor() {
        darkness.reset();
        lastInfectionTickNanos = 0;
        lastSteamUpdateNanos = 0;
        lastSteamExposureNanos = 0;
        clearRoomProjectilesAndEffects();
        worldMap = mapGenerator.generateFloor(currentFloor, 8);
        room = worldMap.getSpawnRoom();
        if (room != null) room.setPlayer(player);
        renderer.loadTheme(worldMap.getTheme());

        renderer.getLightSystem().setAmbientDarkness(
                worldMap.getTheme().getAmbientDarkness());
        updateFloorAmbient();
        updateRoomAmbientOverlay();

        if (room != null) {
            room.setVisited(true);
            Point spawnCenter = room.getCenterSpawnPosition(player.getWidth(),player.getHeight());
            player.setX(spawnCenter.x);
            player.setY(spawnCenter.y);
            player.syncFlashlightPosition();
            if (currentFloor > 1 && weapons.stream().noneMatch(Firearm.class::isInstance)) {
                room.getPickups().addAll(StartingLoadout.createFirearmPickups(player, currentFloor));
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

    private void endGame() {
        isRunning = false;
        SoundService.stopAllSfxLoops();
        // Swing screen changes must run on the event dispatch thread.
        SwingUtilities.invokeLater(() -> {
            if (mainFrame.getContentPane() == this) {
                mainFrame.showGameOver();
            }
        });
    }

    private void winGame() {
        isRunning = false;
        SoundService.stopAllSfxLoops();
        // Swing screen changes must run on the event dispatch thread.
        SwingUtilities.invokeLater(() -> {
            if (mainFrame.getContentPane() == this) {
                mainFrame.showGameWin();
            }
        });
    }

    @Override
    public void removeNotify() {
        if (mainFrame == null || !mainFrame.isTogglingFullscreen()) {
            isRunning = false;
            SoundService.stopAllSfxLoops();
        }
        super.removeNotify();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int panelW = getWidth();
        int panelH = getHeight();
        if (panelW <= 0 || panelH <= 0) {
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        try {
            if (panelW != MainGame.WINDOW_WIDTH || panelH != MainGame.WINDOW_HEIGHT) {
                g2.setColor(Color.BLACK);
                g2.fillRect(0, 0, panelW, panelH);

                double scale = Math.min(
                        (double) panelW / MainGame.WINDOW_WIDTH,
                        (double) panelH / MainGame.WINDOW_HEIGHT
                );
                double offsetX = (panelW - MainGame.WINDOW_WIDTH * scale) / 2.0;
                double offsetY = (panelH - MainGame.WINDOW_HEIGHT * scale) / 2.0;

                g2.translate(offsetX, offsetY);
                g2.scale(scale, scale);
                g2.clipRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            }
            synchronized (stateLock) {
                if (darkness.isJumpscare()) {
                    renderer.renderDarknessJumpscare(g2, darkness.getJumpscareProgress());
                    return;
                }
                renderer.render(g2, player, room, worldMap, projectiles, getPlayerDeathElapsedMs(),
                        enemyProjectiles, roomEffects, darkness, getSteamBlurStrength(System.nanoTime()));
                if (openNote != null) {
                    renderer.renderEnemyNote(g2, openNote);
                }
                if (SoundService.get().isMuted()) {
                    drawMutedBadge(g2);
                }
            }
        } finally {
            g2.dispose();
        }
    }

    private static void drawMutedBadge(Graphics2D g2) {
        String text = "MUTED (M)";
        g2.setFont(new Font("Monospaced", Font.BOLD, 12));
        FontMetrics fm = g2.getFontMetrics();
        int padX = 10;
        int boxW = fm.stringWidth(text) + padX * 2;
        int boxH = 22;
        int boxX = (MainGame.WINDOW_WIDTH - boxW) / 2;
        int boxY = 12;
        g2.setColor(new Color(20, 14, 10, 195));
        g2.fillRoundRect(boxX, boxY, boxW, boxH, 6, 6);
        g2.setColor(new Color(196, 52, 46, 220));
        g2.drawRoundRect(boxX, boxY, boxW, boxH, 6, 6);
        g2.setColor(new Color(255, 228, 170));
        g2.drawString(text, boxX + padX, boxY + (boxH - fm.getHeight()) / 2 + fm.getAscent());
    }
}
