package screens;

import game.MainGame;
import game.StartingLoadout;
import map.Direction;
import map.FloorTheme;
import map.MapGenerator;
import map.Room;
import map.TileType;
import map.WorldMap;
import model.Enemy;
import model.Projectile;
import model.RoomEffect;
import model.puzzle.PasswordPuzzle;
import model.puppet.PuppetPuzzle;
import model.puppet.PuppetSacrifice;
import model.weapon.firearm.Firearm;
import model.weapon.melee.MeleeWeapon;
import model.weapon.Weapon;
import model.weapon.firearm.Pistol;
import model.creep.Deathmoth;
import screens.input.KeyHandler;
import screens.lighting.*;

import java.awt.*;
import java.awt.event.*;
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

    // Key Handling
    private KeyHandler keyH = new KeyHandler();

    // Renderer
    private GameRenderer renderer;
    private EnemyNote openNote;
    private final KeypadUI keypad = new KeypadUI();
    private final PuppetUI puppetUI = new PuppetUI();
    private long lastUpdateNanos;

    public GamePanel(MainGame mainFrame) {
        setPreferredSize(new Dimension(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT));
        this.mainFrame = mainFrame;
        this.renderer = new GameRenderer();
        this.mapGenerator = new MapGenerator();
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent event) {
                synchronized (stateLock) {
                    if (puppetUI.isOpen() && !player.isDead()) {
                        puppetUI.keyPressed(event, room.getPuppetPuzzle(), player);
                    } else if (keypad.isOpen() && !player.isDead()) {
                        keypad.keyPressed(event, room.getPasswordPuzzle(), player);
                    } else {
                        keyH.keyPressed(event);
                    }
                }
            }

            @Override
            public void keyReleased(KeyEvent event) {
                synchronized (stateLock) {
                    keyH.keyReleased(event);
                }
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                synchronized (stateLock) {
                    if (!keypad.isOpen() || player.isDead()) return;
                    double scale = Math.min(getWidth() / (double) MainGame.WINDOW_WIDTH,
                            getHeight() / (double) MainGame.WINDOW_HEIGHT);
                    if (scale <= 0) return;
                    double offsetX = (getWidth() - MainGame.WINDOW_WIDTH * scale) / 2;
                    double offsetY = (getHeight() - MainGame.WINDOW_HEIGHT * scale) / 2;
                    keypad.click((int) ((event.getX() - offsetX) / scale),
                            (int) ((event.getY() - offsetY) / scale), room.getPasswordPuzzle(), player);
                }
            }
        });

        setFocusable(true);
        // Khởi tạo nhân vật, tải file map, load hội thoại cốt truyện đầu game ở đây
        initNewGame();
    }

    public void initNewGame() {
        clearRoomProjectilesAndEffects();
        renderer.clearRoomTransitionVfx();
        this.currentFloor = 1;
        this.openNote = null;
        keypad.close();
        puppetUI.reset();
        lastUpdateNanos = 0;

        this.player = new Player();
        this.playerDeathStartNanos = 0;
        this.weapons = StartingLoadout.createWeapons();
        createFloor();

        if (room != null) {
            room.getPickups().addAll(StartingLoadout.createSpawnPickups(player));
        }

    }

    private void toggleWeapon(PuppetPuzzle puppet) {
        if (puppet != null && puppet.has(PuppetSacrifice.HANDS)) {
            int index = weapons.indexOf(player.getCurrentWeapon());
            if (!weapons.isEmpty() && weapons.get((index + 1) % weapons.size()) instanceof Firearm) {
                puppet.notifyHands();
                return;
            }
        }
        if (weapons.size() < 2) {
            return;
        }
        int currentIndex = weapons.indexOf(player.getCurrentWeapon());
        player.equip(weapons.get((currentIndex + 1) % weapons.size()));
        player.stopAttackAnimation();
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
            double delta = lastUpdateNanos == 0 ? 0.016 : Math.min(0.1, (now - lastUpdateNanos) / 1e9);
            lastUpdateNanos = now;
            boolean closeNote = keyH.consumeCloseNotePress();
            if (openNote != null) {
                boolean toggleNote = keyH.consumePickupPress();
                keyH.consumeDashPress();
                keyH.consumeWeaponSwitchPress();
                if (closeNote || toggleNote) {
                    openNote = null;
                    player.startInteractAnimation();
                }
                return;
            }
            renderer.updateVfx(0.016);
            if (!player.isDead()) {
                updateState(delta);
            }
            if (player.isDead()) {
                puppetUI.reset();
                if (playerDeathStartNanos == 0) {
                    playerDeathStartNanos = System.nanoTime();
                }
                if (getPlayerDeathElapsedMs() >= renderer.getPlayerDeathDurationMs(player)) {
                    endGame();
                }
            }
        }
    }

    private long getPlayerDeathElapsedMs() {
        return playerDeathStartNanos == 0 ? 0
                : TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - playerDeathStartNanos);
    }

    private void updateState(double delta) {
        PasswordPuzzle puzzle = room.getPasswordPuzzle();
        PuppetPuzzle puppet = room.getPuppetPuzzle();
        boolean legs = puppet != null && puppet.has(PuppetSacrifice.LEGS);
        if (puppet != null) {
            if (legs) player.cancelDash();
            if (puppet.has(PuppetSacrifice.HANDS) && player.getCurrentWeapon() instanceof Firearm) {
                Weapon fallback = weapons.stream().filter(MeleeWeapon.class::isInstance).findFirst().orElse(null);
                player.equip(fallback);
                player.stopAttackAnimation();
            }
            if (puppet.mindSmiler() != null) {
                keyH.consumeWeaponSwitchPress();
                player.stopAttackAnimation();
                double dx = (keyH.rightPressed ? 1 : 0) - (keyH.leftPressed ? 1 : 0);
                double dy = (keyH.downPressed ? 1 : 0) - (keyH.upPressed ? 1 : 0);
                puppet.updateMind(player, delta, dx, dy, keyH.consumeDashPress(), keyH.consumePickupPress());
                renderer.getLightSystem().update(room, player, delta);
                return;
            }
            if (puppetUI.isOpen() || puppet.locked()) {
                keyH.consumePickupPress();
                keyH.consumeDashPress();
                keyH.consumeWeaponSwitchPress();
                player.setMoving(false);
                player.stopAttackAnimation();
                puppet.update(player, delta, 0, 0, puppetUI.isOpen());
                puppetUI.update(puppet, delta);
                renderer.getLightSystem().update(room, player, delta);
                return;
            }
        }
        if (puzzle != null && (keypad.isOpen() || puzzle.corruption().transitioning())) {
            keyH.consumePickupPress();
            keyH.consumeDashPress();
            keyH.consumeWeaponSwitchPress();
            player.setMoving(false);
            player.stopAttackAnimation();
            updateProjectiles();
            updatePuzzle(puzzle, delta);
            return;
        }
        room.resolveCombatantOverlaps();
        // Cập nhật trạng thái quái vật, nhân vật di chuyển

        //1. Cập nhật nhân vật
        if (keyH.consumeWeaponSwitchPress()) {
            toggleWeapon(puppet);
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

        if (keyH.consumeDashPress() && !legs) {
            player.startDash(moveX, moveY);
        }

        if (player.isDashing()) {
            player.setFlashlightDirection(player.getDashDirectionX(), player.getDashDirectionY());
        } else if (moveX != 0 || moveY != 0) {
            player.setFlashlightDirection(moveX, moveY);
        }

        double previousX = player.getX();
        double previousY = player.getY();
        player.updateMovement(moveX, moveY, room, legs ? 0.5 : 1);
        if (keyH.consumePickupPress()) {
            PuppetPuzzle.Station station = puppet == null ? null : puppet.nearby(player.getMovementBounds());
            if (station != null && puppet.canOpenOverlay()) {
                puppetUI.open(station);
                player.cancelDash();
                player.setMoving(false);
                player.stopAttackAnimation();
                player.startInteractAnimation();
                return;
            }
            if (puzzle != null && puzzle.canUseTerminal(player.getMovementBounds())) {
                keypad.open();
                player.setMoving(false);
                player.stopAttackAnimation();
                player.startInteractAnimation();
                updatePuzzle(puzzle, delta);
                return;
            }
            String noteId = room.findNearbyEnemyNote(player.getMovementBounds());
            if (noteId != null) {
                openNote = EnemyNote.find(noteId);
                if (openNote != null) {
                    return;
                }
            }
            if (room.collectNearestPickup(player, weapons) instanceof NotePickup note) {
                openNote = EnemyNote.find(note.noteId());
                if (openNote != null) {
                    return;
                }
            }
            if (player.isDead()) {
                return;
            }
        }
        double movedX = player.getX() - previousX;
        double movedY = player.getY() - previousY;
        player.setMoving(movedX != 0 || movedY != 0);
        if (movedX != 0) {
            // Chỉ đổi hướng ngắm khi nhân vật thực sự di chuyển ngang, không phải khi bị tường chặn.
            player.setAimDirection(movedX, 0);
            player.setFacingLeft(movedX < 0);
        }

        // Fire input is processed independently of movement collision, so touching a wall does not block shooting.
        if (player.isDashing() || player.isMovementLocked()) {
            player.stopAttackAnimation();
        } else if (keyH.spacePressed) {
            if (puppet != null && puppet.has(PuppetSacrifice.HANDS)
                    && player.getCurrentWeapon() instanceof Firearm) {
                puppet.notifyHands();
            } else {
                player.requestWeaponAttack();
            }
        }

        player.updateAction(room, projectiles::add);
        updateProjectiles();
        if (room.getEnemies() != null) {
            room.getEnemies().forEach(enemy -> enemy.applyKnockback(room));
        }

        // 2. Kiểm tra chuyển phòng
        if (puzzle != null) {
            updatePuzzle(puzzle, delta);
            if (player.isDead()) return;
        }
        if (puppet != null) puppet.update(player, delta, movedX, movedY, false);
        Direction doorDir = room.checkDoorTrigger(player.getMovementBounds());
        if (doorDir != null) {
            Room nextRoom = worldMap.moveTo(doorDir);
            if (nextRoom != room) {
                if (puzzle != null) puzzle.onExit(player);
                keypad.close();
                this.room = nextRoom;
                this.room.setPlayer(player);
                this.room.setVisited(true);
                Point spawnPos = nextRoom.getDoorSpawnPosition(doorDir);
                player.setX(spawnPos.x);
                player.setY(spawnPos.y);
                player.syncFlashlightPosition();
                if (room.getPuppetPuzzle() != null) room.getPuppetPuzzle().onEntry(doorDir);
                clearRoomProjectilesAndEffects();
                room.getEnemies().forEach(Enemy::onRoomEntered);
                renderer.triggerRoomTransitionVfx();
            }
        }


        //3. Cập nhật Enemy
        if (room.getEnemies() != null) {
            List<Enemy> enemies = room.getEnemies();
            enemies.removeIf(Enemy::isRemovable);

            List<Enemy> enemiesToReplace = new ArrayList<>();
            for (Enemy e : enemies) {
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

        //4. Cap nhat phong
        if (room != null) {
            if (room.getEnemies().isEmpty()
                    && (room.getPuppetPuzzle() == null || room.getPuppetPuzzle().completed())) {
                room.setCleared(true);
                room.openDoors();
            }
            if (room.getRoomType() == Room.RoomType.BOSS &&
                    room.getEnemies().isEmpty() && !worldMap.isFloorCleared()) {
                room.spawnPortal();
                worldMap.setFloorCleared(true);
            }
        }

        //5. Cap nhat chuyen floor
        if (worldMap.isFloorCleared()) {
            Rectangle bound = player.getMovementBounds();
            if (room.getTile((int)player.getCenterX() / Room.TILE_SIZE,
                    (int) player.getCenterY() / Room.TILE_SIZE)  == TileType.PORTAL) {
                if (currentFloor < FloorTheme.LEVEL_3_OFFICE.getFloorLevel()) {
                    currentFloor++;
                    if (currentFloor == FloorTheme.LEVEL_3_OFFICE.getFloorLevel()) {
                        weapons.removeIf(Pistol.class::isInstance);
                        player.equip(weapons.get(0));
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
        if (room.getPasswordPuzzle() == null || room.getPasswordPuzzle() != puzzle) {
            renderer.getLightSystem().update(room, player, 0.016);
        }

    }

    private void updatePuzzle(PasswordPuzzle puzzle, double delta) {
        puzzle.update(player, delta);
        keypad.update(puzzle, delta);
        if (player.isDead()) keypad.close();
        renderer.getLightSystem().update(room, player, delta);
    }

    private void createFloor() {
        keypad.close();
        puppetUI.reset();
        clearRoomProjectilesAndEffects();
        worldMap = mapGenerator.generateFloor(currentFloor, 8);
        room = worldMap.getSpawnRoom();
        if (room != null) room.setPlayer(player);
        renderer.loadTheme(worldMap.getTheme());

        renderer.getLightSystem().setAmbientDarkness(
                worldMap.getTheme().getAmbientDarkness());

        if (room != null) {
            room.setVisited(true);
            Point spawnCenter = room.getCenterSpawnPosition(player.getWidth(),player.getHeight());
            player.setX(spawnCenter.x);
            player.setY(spawnCenter.y);
            player.syncFlashlightPosition();
            if (weapons.size() == 1) {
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

    private void endGame() {
        isRunning = false;
        // Swing screen changes must run on the event dispatch thread.
        SwingUtilities.invokeLater(() -> {
            if (mainFrame.getContentPane() == this) {
                mainFrame.showGameOver();
            }
        });
    }

    private void winGame() {
        isRunning = false;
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
                renderer.render(g2, player, room, worldMap, projectiles, getPlayerDeathElapsedMs(),
                        enemyProjectiles, roomEffects);
                if (puppetUI.isOpen() && !player.isDead()) {
                    puppetUI.render(g2, room.getPuppetPuzzle());
                }
                if (keypad.isOpen() && !player.isDead()) {
                    keypad.render(g2, room.getPasswordPuzzle());
                }
                if (openNote != null) {
                    renderer.renderEnemyNote(g2, openNote);
                }
            }
        } finally {
            g2.dispose();
        }
    }
}
