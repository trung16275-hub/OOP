package screens;

import game.ExperimentController;
import game.MainGame;
import game.DarknessController;
import game.DarknessState;
import game.SafeZone;
import game.SteamHazard;
import game.SteamState;
import map.*;
import model.Combatant;
import model.Enemy;
import model.Projectile;
import model.RoomEffect;
import model.boss.Boss;
import model.boss.Boss1;
import model.boss.Boss4;
import model.boss.boss2.Boss2;
import model.creep.ScaldHound;
import model.pickup.ContainerPickup;
import model.pickup.Floor3KeyPickup;
import model.pickup.Pickup;
import model.player.Player;
import model.prop.ContainerState;
import model.prop.RoomProp;
import model.prop.SpecimenContainer;
import model.weapon.melee.Bat;
import model.weapon.AlmondWater;
import model.weapon.firearm.Firearm;
import model.weapon.firearm.Pistol;
import screens.lighting.LightSystem;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.List;


public class GameRenderer {
    private final SmilerRenderer smilerRenderer = new SmilerRenderer();
    private static final boolean SHOW_COMBAT_DEBUG = true;

    // Thời gian hiển thị mỗi frame; tăng giá trị để animation chậm hơn.
    private static final int PLAYER_IDLE_FRAME_DURATION_MS = 250;
    private static final int PLAYER_WALK_FRAME_DURATION_MS = 190;
    private static final int PLAYER_ATTACK_FRAME_DURATION_MS = 80;
    private static final int PLAYER_PICKUP_FRAME_DURATION_MS = 140;
    private static final int PLAYER_INTERACT_FRAME_DURATION_MS = 140;
    private static final int PLAYER_DEATH_FRAME_DURATION_MS = 200;
    private static final int VHS_GRAIN_FRAME_COUNT = 4;
    private static final double ROOM_TRANSITION_DURATION_SEC = 0.40;
    private static final double VHS_FRAME_DURATION_SEC = 0.055;
    private static final long ENV_GIF_FRAME_DURATION_MS = 220L;
    // Horizontal body offsets from each Bat frame's center, as fractions of frame height.
    private static final float[] BAT_IDLE_BODY_OFFSETS = {0.08f, 0.08f, 0.08f, 0.06f};
    private static final float[] BAT_WALK_BODY_OFFSETS = {-0.10f, -0.13f, -0.03f, -0.10f};
    private static final float[] BAT_ATTACK_BODY_OFFSETS = {0.12f, -0.04f, -0.21f, -0.10f};
    private static final float[] BAT_HURT_BODY_OFFSETS = {0.02f, 0.17f, 0.02f, -0.09f};

    private BufferedImage contactShadowImage;
    private BufferedImage aoNorthImage;
    private BufferedImage aoWestImage;
    private BufferedImage aoEastImage;
    private BufferedImage aoSouthImage;

    private BufferedImage basefloorImage;
    private BufferedImage basewallImage;
    private BufferedImage wallTopRimImage;
    private BufferedImage wallBotRimImage;
    private String portalSpritePath;
    private BufferedImage doorClosedImage;
    private BufferedImage wallBorderBottomImage;
    private BufferedImage wallBorderLeftImage;
    private BufferedImage wallBorderRightImage;
    private BufferedImage wallBorderTopImage;
    private BufferedImage wallCornerBottomLeftImage;
    private BufferedImage wallCornerBottomRightImage;
    private BufferedImage wallCornerTopLeftImage;
    private BufferedImage wallCornerTopRightImage;
    private final AnimationCatalog animations = AnimationCatalog.getInstance();
    private BufferedImage heartImage;
    private BufferedImage bulletImage;
    private BufferedImage armorImage;
    private BufferedImage floorWearPatch;
    private float floor1TintR = 0.76f;
    private float floor1TintG = 0.70f;
    private float floor1TintB = 0.42f;

    private final Map<String, BufferedImage> decalCache = new HashMap<>();
    private final Map<String, BufferedImage[]> gifCache = new HashMap<>();

private final java.util.Map<String, BufferedImage[]> customSpriteCache = new java.util.HashMap<>();
    //Light System
    private final LightSystem lightSystem = new LightSystem();
    private SteamScreenEffect steamScreenEffect;

    // Room-change VHS grain transition VFX
    private final BufferedImage[] vhsGrainFrames;
    private double roomTransitionElapsedSec;
    private double roomTransitionRemainingSec;

    public GameRenderer() {

        armorImage = AssetLoader.loadImage("/player/informationBar/armor.png");
        heartImage = AssetLoader.loadImage("/player/informationBar/heart.png");
        bulletImage = AssetLoader.loadImage("/player/informationBar/bullet.png");
        vhsGrainFrames = loadVhsGrainFrames();

        initShadowSprites();
        floorWearPatch = createFloorWearPatch(48);
    }
    public void render(Graphics2D g2, Player player, Room room) {
        render(g2, player, room, null);
    }

    public void render(Graphics2D g2, Player player, Room room, WorldMap worldMap) {
        render(g2, player, room, worldMap, java.util.Collections.emptyList());
    }

    public void render(Graphics2D g2, Player player, Room room, WorldMap worldMap,
                       List<Projectile> projectiles) {
        render(g2, player, room, worldMap, projectiles, 0);
    }

    void render(Graphics2D g2, Player player, Room room, WorldMap worldMap,
                List<Projectile> projectiles, long playerDeathElapsedMs) {
        render(g2, player, room, worldMap, projectiles, playerDeathElapsedMs, List.of(), List.of(), null, 0);
    }

    void render(Graphics2D g2, Player player, Room room, WorldMap worldMap,
                List<Projectile> projectiles, long playerDeathElapsedMs,
<<<<<<< HEAD
                List<Projectile> enemyProjectiles, List<RoomEffect> roomEffects,
                DarknessController darkness, float steamBlurStrength) {
        if (steamBlurStrength > 0) {
            if (steamScreenEffect == null) steamScreenEffect = new SteamScreenEffect();
            steamScreenEffect.render(g2, steamBlurStrength, scene -> renderWorld(scene, player, room, worldMap,
                    projectiles, playerDeathElapsedMs, enemyProjectiles, roomEffects, darkness));
        } else {
            renderWorld(g2, player, room, worldMap, projectiles, playerDeathElapsedMs,
                    enemyProjectiles, roomEffects, darkness);
        }

        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (player != null && !player.isDead()) {
            Rectangle playerBounds = player.getMovementBounds();
            String noteId = room.findNearbyEnemyNote(playerBounds);
            boolean nearBossDoor = worldMap != null && worldMap.isNearLockedBossDoor(playerBounds);
            if (nearBossDoor && worldMap.getKeysCollected() >= worldMap.getKeysRequired()) {
                renderPickupPrompt(g2, "Mở cửa phòng boss");
            } else if (noteId != null && EnemyNote.find(noteId) != null) {
                renderPickupPrompt(g2, "Đọc hồ sơ");
            } else {
                Pickup pickup = room.findNearestPickup(playerBounds);
                if (pickup != null) {
                    renderPickupPrompt(g2, pickup.prompt());
                } else if (nearBossDoor) {
                    renderPickupPrompt(g2, "Cần đủ " + worldMap.getKeysRequired() + " chìa khóa");
                }
            }
        }

        if (worldMap != null && worldMap.getFloorLevel() != 1) {
            renderMiniMap(g2, worldMap);
        }
        if (player != null) {
            renderPlayerStats(g2, player);
            if (worldMap != null) {
                renderFloorProgress(g2, player, worldMap);
            }
        }

        renderBossHealthBar(g2, room);
        renderRoomTransitionVfx(g2);

    }

    private void renderFloorProgress(Graphics2D g2, Player player, WorldMap worldMap) {
        boolean showInfection = worldMap.getTheme() == FloorTheme.LEVEL_2_PIPEDREAM;
        g2.setColor(new Color(20, 26, 18, 200));
        g2.fillRoundRect(10, 94, 150, showInfection ? 40 : 24, 8, 8);
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        if (showInfection) {
            g2.setColor(new Color(190, 230, 147));
            g2.drawString("Infection " + player.getInfection() + "%", 20, 110);
        }
        g2.setColor(Color.WHITE);
        g2.drawString("Chìa khóa " + worldMap.getKeysCollected() + "/" + worldMap.getKeysRequired(),
                20, showInfection ? 126 : 110);
    }

    private void renderWorld(Graphics2D g2, Player player, Room room, WorldMap worldMap,
                             List<Projectile> projectiles, long playerDeathElapsedMs,
                             List<Projectile> enemyProjectiles, List<RoomEffect> roomEffects, DarknessController darkness) {
=======
                List<Projectile> enemyProjectiles, List<RoomEffect> roomEffects) {
        ExperimentController experiment = worldMap == null ? null : worldMap.getExperiment();
        boolean inExitRoom = experiment != null && room == experiment.getExitRoom();
<<<<<<< HEAD
>>>>>>> 4d7404af193444eecd0820304acae4402fc837b8
=======
>>>>>>> origin/floor3_ver1
        // 1. Fill entire screen with the abyss/void color BEFORE camera translation
        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);

        int roomPxWidth = room.getWidth() * Room.TILE_SIZE;
        int roomPxHeight = room.getHeight() * Room.TILE_SIZE;

        int camX = roomPxWidth <= MainGame.WINDOW_WIDTH
                ? -(MainGame.WINDOW_WIDTH - roomPxWidth) / 2
                : (int) Math.max(0, Math.min(player.getX() - MainGame.WINDOW_WIDTH / 2, roomPxWidth - MainGame.WINDOW_WIDTH));
        int camY = roomPxHeight <= MainGame.WINDOW_HEIGHT
                ? -(MainGame.WINDOW_HEIGHT - roomPxHeight) / 2
                : (int) Math.max(0, Math.min(player.getY() - MainGame.WINDOW_HEIGHT / 2, roomPxHeight - MainGame.WINDOW_HEIGHT));
        // 2. Translate world
        g2.translate(-camX, -camY);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        // 3. Render room & entities
        renderRoom(g2, room);
        renderDecals(g2, room.getFloorDecals());
        renderRoomEffects(g2, roomEffects);

        for (Pickup pickup : room.getPickups()) {
            if (!(pickup instanceof ContainerPickup)) {
                renderPickupSprite(g2, pickup.prop());
            }
        }

        renderWallAmbientOcclusion(g2, room);

        renderEntitiesAndPropsYSorted(g2, room, player, playerDeathElapsedMs);
        renderProjectiles(g2, projectiles);
        renderEnemyProjectiles(g2, enemyProjectiles);
        renderForegroundLowerWalls(g2, room);
        renderSteamHazards(g2, room);

        g2.translate(camX, camY); // reset before rendering HUD/minimap

        boolean cycle = darkness != null && worldMap != null && darkness.isActive()
                && darkness.applies(worldMap.getFloorLevel(), room);
        boolean blackout = cycle && darkness.getState() == DarknessState.DARKNESS;
        float power = cycle ? darkness.getRoomPower() : 1f;
        SafeZone zone = cycle ? darkness.getSafeZone(room) : null;
        lightSystem.render(g2, player, room, camX, camY, power, zone, blackout);
        g2.translate(-camX, -camY);
<<<<<<< HEAD
<<<<<<< HEAD
        if (blackout) {
            for (Point point : darkness.getSmilers(room)) {
                renderApparition(g2, room, player, point, 0.88f);
            }
        }
        if (cycle && darkness.showDoorWarning() && player != null) {
            renderDoorWarning(g2, player, camX, camY);
        }
        renderCombatTelegraphs(g2, room, player);
        if (SHOW_COMBAT_DEBUG && !blackout) {
=======
=======
>>>>>>> origin/floor3_ver1
        if (inExitRoom) {
            renderExitTerminal(g2, experiment);
            renderExitSign(g2, worldMap, room);
        }
        if (SHOW_COMBAT_DEBUG && experiment == null) {
<<<<<<< HEAD
>>>>>>> 4d7404af193444eecd0820304acae4402fc837b8
=======
>>>>>>> origin/floor3_ver1
            for (Enemy enemy : room.getEnemies()) {
                if (enemy != null && !enemy.isDead()
                        && !(enemy instanceof Boss4 boss4 && boss4.isSubmergedInWall())) {
                    renderDetectionRange(g2, enemy, enemy.getDetectionRange(),
                            new Color(0, 255, 0, 12), new Color(0, 255, 0, 190), camX, camY);
                }
            }
            for (Enemy enemy : room.getEnemies()) {
                if (enemy != null && !enemy.isDead()
                        && !(enemy instanceof Boss4 boss4 && boss4.isSubmergedInWall())) {
                    renderHitbox(g2, enemy);
                }
            }
            if (player != null && !player.isDead()) {
                renderPlayerHitboxes(g2, player);
                renderBatHitbox(g2, player);
            }
        }
        g2.translate(camX, camY);
<<<<<<< HEAD
    }

    private void renderDoorWarning(Graphics2D g, Player player, int camX, int camY) {
        String text = "Lối đi tạm thời bị chặn";
        g.setFont(new Font("SansSerif", Font.BOLD, 13));
        int width = g.getFontMetrics().stringWidth(text);
        int x = Math.max(camX + 12, Math.min(camX + MainGame.WINDOW_WIDTH - width - 12,
                (int) player.getCenterX() - width / 2));
        int y = Math.max(camY + 24, (int) player.getY() - 10);
        g.setColor(new Color(22, 15, 12, 220));
        g.fillRoundRect(x - 6, y - 15, width + 12, 20, 6, 6);
        g.setColor(new Color(255, 217, 155));
        g.drawString(text, x, y);
    }
=======
        if (player != null && !player.isDead()) {
            Rectangle playerBounds = player.getMovementBounds();
            String noteId = room.findNearbyEnemyNote(playerBounds);
            if (inExitRoom && experiment.getTerminal().isNear(playerBounds)
                    && !experiment.getTerminal().isUnlocked()) {
                if (experiment.isCarryingKey()) {
                    renderPickupPrompt(g2, "Cắm chìa khóa");
                } else {
                    renderPrompt(g2, "", "Cần một chìa khóa để cắm");
                }
            } else if (noteId != null && EnemyNote.find(noteId) != null) {
                renderPickupPrompt(g2, "Đọc hồ sơ");
            } else {
                Pickup pickup = room.findNearestPickup(playerBounds);
                if (pickup instanceof Floor3KeyPickup && experiment != null && experiment.isCarryingKey()) {
                    renderPrompt(g2, "", "Bạn đang mang một chìa khóa");
                } else if (pickup != null) {
                    renderPickupPrompt(g2, pickup.prompt());
                }
            }
        }

        if (worldMap != null) {
            renderMiniMap(g2, worldMap);
        }
        if (experiment != null) {
            renderExperimentHud(g2, experiment, room);
        }
        if (player != null) {
            renderPlayerStats(g2, player);
        }
>>>>>>> 4d7404af193444eecd0820304acae4402fc837b8

    private void renderApparition(Graphics2D g, Room room, Player player, Point point, float opacity) {
        if (point == null || player == null || opacity <= 0f) return;
        Rectangle feet = player.getMovementBounds();
        double x = feet.getCenterX(), y = feet.getCenterY();
        int steps = Math.max(1, (int) Math.ceil(point.distance(x, y) / 3));
        for (int step = 1; step <= steps; step++) {
            int sampleX = (int) (x + (point.x - x) * step / steps);
            int sampleY = (int) (y + (point.y - y) * step / steps);
            if (room.checkCollision(new Rectangle(sampleX, sampleY, 1, 1))) return;
        }
        smilerRenderer.render(g, point.x, point.y, 0.63, opacity);
    }

    public void renderDarknessJumpscare(Graphics2D g, float progress) {
        smilerRenderer.renderJumpscare(g, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, progress);
    }

    //Load theme refer to floor
    public void loadTheme(FloorTheme theme) {
        String path = theme.getAssetsPath();
        basefloorImage = AssetLoader.loadImage(path + "tile_floor_backrooms.png");
        basewallImage = AssetLoader.loadImage(path + "wall_baseboard.png");
        wallTopRimImage = AssetLoader.loadImage(path + "wall_top_rim.png");
        wallBotRimImage = (theme == FloorTheme.LEVEL_2_PIPEDREAM)
                ? basewallImage
                : AssetLoader.loadImage(path + "wall_bottom_rim.png");

        if (theme == FloorTheme.LEVEL_0_LOBBY && basefloorImage != null) {
            calibrateFloor1PaletteTint(basefloorImage);
        }

        wallBorderBottomImage = AssetLoader.loadImage(path + "wall_border.png");
        wallBorderLeftImage = rotate90Clockwise(wallBorderBottomImage);
        wallBorderTopImage = rotate90Clockwise(wallBorderLeftImage);
        wallBorderRightImage = rotate90Clockwise(wallBorderTopImage);

        wallCornerBottomLeftImage = AssetLoader.loadImage(path + "wall_corner.png");
        wallCornerTopLeftImage = rotate90Clockwise(wallCornerBottomLeftImage);
        wallCornerTopRightImage = rotate90Clockwise(wallCornerTopLeftImage);
        wallCornerBottomRightImage = rotate90Clockwise(wallCornerTopRightImage);

        portalSpritePath = switch (theme) {
            case LEVEL_0_LOBBY -> "/floor1/tiles_addon/tile_portal_noclip.gif";
            case LEVEL_2_PIPEDREAM -> path + "wall_doorway_opened.png";
            case LEVEL_3_OFFICE -> path + "wall_doorway_opened.png";
        };
        doorClosedImage = AssetLoader.loadImage(path + "wall_doorway_closed.png");
        lightSystem.setTheme(theme);
    }

    private void renderPickupSprite(Graphics2D g2, RoomProp prop) {
        BufferedImage sprite = getCachedImage(prop.spriteKey());
        if (sprite != null) {
            g2.drawImage(sprite, prop.x(), prop.y(), prop.width(), prop.height(), null);
        }
    }

    private void renderSteamHazards(Graphics2D g2, Room room) {
        if (room.getSteamHazards().isEmpty()) return;
        BufferedImage vent = getCachedImage("/floor2/tiles/tile_steam_vent_idle.png");
        for (SteamHazard hazard : room.getSteamHazards()) {
            SteamState state = hazard.getState();
            double elapsed = hazard.getElapsed();
            double angle = Math.atan2(hazard.getDirection().getDy(), hazard.getDirection().getDx());
            Graphics2D steam = (Graphics2D) g2.create();
            try {
                if (vent != null) renderSteamVent(g2, vent, hazard, angle);
                if (state == SteamState.NORMAL) continue;

                Shape plume = hazard.getPlume();
                Rectangle bounds = plume.getBounds();
                boolean active = state == SteamState.ACTIVE;
                // Clip the animated puffs to the shape used for collision.
                steam.clip(plume);
                if (active) {
                    steam.setColor(new Color(217, 222, 225, 135));
                    steam.fill(plume);
                }
                steam.translate(hazard.getNozzleX(), hazard.getNozzleY());
                steam.rotate(angle);
                int reach = hazard.getDirection().getDx() != 0 ? bounds.width : bounds.height;
                int puffs = active ? Math.max(12, reach / 13) : 4;
                for (int i = 0; i < puffs; i++) {
                    double progress = (elapsed * (active ? 1.9 : 1.15) + (double) i / puffs) % 1.0;
                    double x = progress * reach;
                    double y = Math.sin(i * 2.4 + elapsed * 5) * (active ? 10 : 4);
                    double width = (active ? 16 : 6) + progress * (active ? 24 : 8);
                    double height = width * 0.58;
                    int alpha = (int) ((active ? 175 : 93) * (1 - 0.55 * progress));
                    steam.setColor(new Color(237, 240, 242, alpha));
                    steam.fill(new Ellipse2D.Double(x - width / 2, y - height / 2, width, height));
                }
            } finally {
                steam.dispose();
            }
        }
    }

    private void renderSteamVent(Graphics2D g2, BufferedImage sprite, SteamHazard hazard, double angle) {
        Graphics2D vent = (Graphics2D) g2.create();
        try {
            vent.translate(hazard.getNozzleX(), hazard.getNozzleY());
            vent.rotate(angle);
            // Draw only the grille, leaving the room's wall texture around it.
            vent.drawImage(sprite, -16, -12, 1, 12, 57, 57, 189, 189, null);
        } finally {
            vent.dispose();
        }
    }

    void renderEnemyNote(Graphics2D g2, EnemyNote note) {
        Graphics2D overlay = (Graphics2D) g2.create();
        try {
            overlay.setColor(new Color(0, 0, 0, 188));
            overlay.fillRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
            overlay.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            BufferedImage portrait = getCachedImage(note.imagePath());
            String[] bodyLines = note.body().split("\\R");
            int width = portrait == null ? 700 : 900;
            int height = Math.max(270, 155 + (bodyLines.length - 1) * 28);
            int x = (MainGame.WINDOW_WIDTH - width) / 2;
            int y = (MainGame.WINDOW_HEIGHT - height) / 2;
            Color accent = new Color(46, 211, 111);
            overlay.setPaint(new GradientPaint(x, y, new Color(9, 28, 19),
                    x, y + height, new Color(3, 10, 7)));
            overlay.fillRect(x, y, width, height);
            overlay.setColor(new Color(24, 87, 53));
            overlay.drawRect(x, y, width - 1, height - 1);
            overlay.drawLine(x + 28, y + 72, x + width - 28, y + 72);
            overlay.drawLine(x + 28, y + height - 56, x + width - 28, y + height - 56);
            overlay.setPaint(new GradientPaint(x, y, new Color(46, 211, 111, 80),
                    x, y + 9, new Color(46, 211, 111, 0)));
            overlay.fillRect(x + 1, y + 1, 71, 9);
            overlay.setColor(accent);
            overlay.fillRect(x, y, 72, 3);
            overlay.setFont(new Font(Font.MONOSPACED, Font.BOLD, 27));
            overlay.drawString(note.title(), x + 28, y + 49);

            if (portrait != null) {
                int portraitSize = 124;
                int portraitX = x + width - portraitSize - 28;
                int portraitY = y + 81;
                overlay.setPaint(new GradientPaint(portraitX, portraitY, new Color(13, 39, 25),
                        portraitX, portraitY + portraitSize, new Color(3, 9, 6)));
                overlay.fillRect(portraitX, portraitY, portraitSize, portraitSize);
                overlay.setColor(new Color(27, 104, 62));
                overlay.drawRect(portraitX, portraitY, portraitSize - 1, portraitSize - 1);
                double scale = Math.min((portraitSize - 16.0) / portrait.getWidth(),
                        (portraitSize - 16.0) / portrait.getHeight());
                int imageWidth = (int) Math.round(portrait.getWidth() * scale);
                int imageHeight = (int) Math.round(portrait.getHeight() * scale);
                overlay.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                overlay.drawImage(portrait,
                        portraitX + (portraitSize - imageWidth) / 2,
                        portraitY + (portraitSize - imageHeight) / 2,
                        imageWidth, imageHeight, null);
            }

            overlay.setColor(new Color(209, 228, 216));
            overlay.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 19));
            int lineY = y + 110;
            for (String line : bodyLines) {
                overlay.drawString(line, x + 28, lineY);
                lineY += 28;
            }

            overlay.setColor(accent);
            overlay.setFont(new Font(Font.MONOSPACED, Font.BOLD, 15));
            overlay.drawString("[F] Đóng", x + 28, y + height - 24);
        } finally {
            overlay.dispose();
        }
    }

    private void renderPickupPrompt(Graphics2D g2, String text) {
        renderPrompt(g2, "[F]", text);
    }

    private void renderPrompt(Graphics2D g2, String key, String text) {
        Graphics2D prompt = (Graphics2D) g2.create();
        try {
            prompt.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
            FontMetrics metrics = prompt.getFontMetrics();
            int infoOffset = key.isEmpty() ? 16 : 30 + metrics.stringWidth(key);
            int width = infoOffset + metrics.stringWidth(text) + 16;
            int height = metrics.getHeight() + 12;
            int x = (MainGame.WINDOW_WIDTH - width) / 2;
            int y = MainGame.WINDOW_HEIGHT - height - 24;
            int baseline = y + 6 + metrics.getAscent();

            prompt.setColor(new Color(0, 0, 0, 185));
            prompt.fillRect(x, y, width, height);
            prompt.setColor(new Color(95, 222, 129));
            prompt.fillRect(x, y, width, 1);
            prompt.drawString(key, x + 16, baseline);
            prompt.setColor(Color.WHITE);
            prompt.drawString(text, x + infoOffset, baseline);
        } finally {
            prompt.dispose();
        }
    }

    private void renderPlayerStats(Graphics2D g2, Player player) {
        Graphics2D hud = (Graphics2D) g2.create();
        try {
            hud.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

            hud.translate(10, 10);
            hud.scale(0.75, 0.75);
            int x = 0;
            int y = 0;
            int width = 200;
            int height = 104;

            // Khung HUD ngoài.
            hud.setColor(new Color(35, 28, 22, 105));
            hud.fillRoundRect(x, y, width, height, 8, 8);
            hud.setColor(new Color(215, 196, 150, 100));
            hud.drawRoundRect(x, y, width - 1, height - 1, 8, 8);

            hud.setFont(new Font("Minecraftia", Font.BOLD, 18));

            // Thanh HP.
            if (heartImage != null) {
                hud.drawImage(heartImage, x + 10, y + 10, 28, 28, null);
            }
            hud.setColor(Color.WHITE);
            hud.drawString(player.getHp() + " / " + player.getMaxHp(), x + 43, y + 29);

            int hpBarX = x + 128;
            int hpBarY = y + 13;
            int hpBarWidth = 58;
            int hpBarHeight = 16;
            double hpRatio = player.getMaxHp() <= 0
                    ? 0
                    : (double) player.getHp() / player.getMaxHp();

            hud.setColor(new Color(45, 32, 25));
            hud.fillRect(hpBarX, hpBarY, hpBarWidth, hpBarHeight);
            hud.setColor(new Color(170, 35, 25));
            hud.fillRect(hpBarX + 2, hpBarY + 2,
                    (int) ((hpBarWidth - 4) * hpRatio), hpBarHeight - 4);

            // Thanh Armor ở hàng dưới, bên trái.
            hud.setColor(Color.WHITE);
            if (armorImage != null) {
                hud.drawImage(armorImage, x + 10, y + 43, 28, 28, null);
            }
            hud.drawString(String.valueOf(player.getArmor()), x + 43, y + 64);

            // Số đạn ở hàng dưới, bên phải.
            if (player.getCurrentWeapon() instanceof Firearm firearm) {
                if (bulletImage != null) {
                    hud.drawImage(bulletImage, x + 100, y + 33, 50, 50, null);
                }
                hud.drawString(firearm.getAmmo() + " / " + firearm.getMagazineSize(),
                        x + 140, y + 64);
            }

                // Dash cooldown indicator: empty while recharging, full when Q is ready.
                int dashBarX = x + 48;
                int dashBarY = y + 83;
                int dashBarWidth = 138;
                int dashBarHeight = 12;
                double dashProgress = player.getDashCooldownProgress();
                hud.setFont(new Font("Minecraftia", Font.BOLD, 12));
                hud.setColor(Color.BLACK);
                hud.setColor(new Color(45, 32, 25));
                hud.fillRoundRect(dashBarX, dashBarY, dashBarWidth, dashBarHeight, 6, 6);
                hud.setColor(dashProgress >= 1.0
                    ? new Color(65, 190, 105)
                    : new Color(70, 145, 190));
                hud.fillRoundRect(dashBarX + 2, dashBarY + 2,
                    (int) ((dashBarWidth - 4) * dashProgress), dashBarHeight - 4, 5, 5);


        } finally {
            hud.dispose();
        }
    }

    private void renderMiniMap(Graphics2D g2, WorldMap worldMap) {
        int cellSize = 11;
        int gap = 2;
        int gridSize = WorldMap.GRID_SIZE;
        int mapWidth = gridSize * cellSize + (gridSize - 1) * gap;
        int mapHeight = gridSize * cellSize + (gridSize - 1) * gap;
        int startX = MainGame.WINDOW_WIDTH - mapWidth - 18;
        int startY = 18;

        Graphics2D mini = (Graphics2D) g2.create();
        try {
            mini.setColor(new Color(20, 20, 25, 90));
            mini.fillRoundRect(startX - 5, startY - 5, mapWidth + 10, mapHeight + 10, 8, 8);

            for (int gx = 0; gx < gridSize; gx++) {
                for (int gy = 0; gy < gridSize; gy++) {
                    Room room = worldMap.getRoom(gx, gy);
                    if (room == null) {
                        continue;
                    }

                    if (!room.isVisited() && !worldMap.hasVisitedNeighbor(gx,gy)) {
                        continue;
                    }

                    int x = startX + gx * (cellSize + gap);
                    int y = startY + gy * (cellSize + gap);

                    if (room == worldMap.getCurrentRoom()) {
                        mini.setColor(new Color(78, 180, 220, 210));
                    } else if (room.isVisited()) {
                        mini.setColor(new Color(145, 145, 145, 125));
                    } else {
                        mini.setColor(new Color(45, 45, 55, 125));
                    }
                    mini.fillRoundRect(x, y, cellSize, cellSize, 2, 2);

                    // Chỉ hiện dấu boss tầng 3 sau khi người chơi đã bước qua cửa EXIT.
                    if (room.getRoomType() == Room.RoomType.BOSS
                            && (worldMap.getExperiment() == null || room.isVisited())) {
                        mini.setColor(Color.RED);
                        mini.fillOval(x + 3, y + 3, cellSize - 6, cellSize - 6);
                    }

                    if (room.getRoomType() == Room.RoomType.SPAWN) {
                        mini.setColor(Color.YELLOW);
                        mini.fillOval(x + 3, y + 3, cellSize - 6, cellSize - 6);
                    }
                }
            }
        } finally {
            mini.dispose();
        }
    }
    private void renderBackground(Graphics2D g2) {
        // Sau này thay bằng vẽ tile map; hiện tại là nền tối
        g2.setColor(new Color(25, 25, 30));
        g2.fillRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
    }
    private String getPlayerSpriteKey(Player player) {
    if (player.getCurrentWeapon() == null || player.getCurrentWeapon() instanceof AlmondWater) {
        return "player_unarmed";
    }
    if (player.getCurrentWeapon() instanceof Pistol) {
        return "player_pistol";
    }
    String weaponName = player.getCurrentWeapon().getName();
    return "Bat".equalsIgnoreCase(weaponName) ? "player_bat" : "player_ak47";
}
    int getPlayerDeathDurationMs(Player player) {
        BufferedImage[] frames = animations.getFrames(getPlayerSpriteKey(player) + ".death");
        return frames == null ? 0 : frames.length * PLAYER_DEATH_FRAME_DURATION_MS;
    }

    private void renderPlayer(Graphics2D g2, Player player, long deathElapsedMs) {
        int x = (int) player.getX();
        int y = (int) player.getY();
        int w = player.getWidth();
        int h = player.getHeight();
        Rectangle feet = player.getHurtBounds();

        // 1. Vẽ vòng tỏa hương Almond Water dưới chân nhân vật (trong 4 giây hiệu lực)
        if (player.getCurrentWeapon() instanceof AlmondWater almondWater && almondWater.isAuraActive()) {
            double progress = almondWater.getAuraProgress();
            double maxR = almondWater.getRepelRadius();
            double expandFactor = Math.min(1.0, progress / 0.1);
            int r = (int) (maxR * expandFactor);
            float alpha = (float) Math.max(0.08, 0.35 * (1.0 - progress));

            int cx = feet.x + feet.width / 2;
            int cy = feet.y + feet.height / 2;

            java.awt.Composite oldComp = g2.getComposite();
            g2.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, alpha));
            g2.setColor(new Color(235, 222, 195));
            g2.fillOval(cx - r, cy - r, r * 2, r * 2);

            g2.setComposite(java.awt.AlphaComposite.getInstance(
                    java.awt.AlphaComposite.SRC_OVER, Math.min(0.65f, alpha * 2.0f)));
            g2.drawOval(cx - r, cy - r, r * 2, r * 2);
            g2.setComposite(oldComp);
        }

        // 2. Nếu đang mở nắp chai Almond Water -> phát 6 frame repel_0..5
        if (!player.isDead()
                && player.getCurrentWeapon() instanceof AlmondWater almondWater
                && almondWater.isOpeningAnimationActive()) {
            BufferedImage[] openFrames = loadCustomFrames("/player/almondwater/repel", 6);
            if (openFrames != null && openFrames.length > 0) {
                int frameIndex = almondWater.getOpenFrameIndex(openFrames.length);
                BufferedImage frame = openFrames[frameIndex];

                float scale = (float) h / frame.getHeight();
                int drawHeight = Math.round(frame.getHeight() * scale);
                int drawWidth = Math.round(frame.getWidth() * scale);
                int drawX = x + (w - drawWidth) / 2;
                int drawY = y + h - drawHeight;

                int shadowW = Math.round(feet.width * 1.15f);
                int shadowH = Math.max(8, Math.round(shadowW * 0.35f));
                renderContactShadow(g2, feet.x + feet.width / 2, feet.y + feet.height + 2, shadowW, shadowH);

                if (player.isFacingLeft()) {
                    g2.drawImage(frame, drawX + drawWidth, drawY, -drawWidth, drawHeight, null);
                } else {
                    g2.drawImage(frame, drawX, drawY, drawWidth, drawHeight, null);
                }
                return;
            }
        }

        // 3. Các trạng thái còn lại của Player (giữ nguyên code cũ của nhóm)
        String spriteKey = getPlayerSpriteKey(player);
        long now = System.currentTimeMillis();
        BufferedImage[] pickupFrames = animations.getFrames("player.pickup");
        long pickupStartTime = player.getPickupAnimationStartTime();
        long pickupEndTime = pickupStartTime
                + (pickupFrames == null ? 0 : pickupFrames.length * PLAYER_PICKUP_FRAME_DURATION_MS);
        BufferedImage[] interactFrames = animations.getFrames("player.interact");
        long interactStartTime = player.getInteractAnimationStartTime();
        if (interactStartTime >= pickupStartTime && interactStartTime < pickupEndTime) {
            interactStartTime = pickupEndTime;
        }
        long interactEndTime = interactStartTime
                + (interactFrames == null ? 0 : interactFrames.length * PLAYER_INTERACT_FRAME_DURATION_MS);

        long hurtStartTime = player.getHurtAnimationStartTime();
        if (hurtStartTime >= pickupStartTime && hurtStartTime < pickupEndTime) {
            hurtStartTime = pickupEndTime;
        }
        if (hurtStartTime >= interactStartTime && hurtStartTime < interactEndTime) {
            hurtStartTime = interactEndTime;
        }
        long hurtElapsed = now - hurtStartTime;
        String state = player.isDead() ? "death"
                : pickupStartTime > 0 && now < pickupEndTime ? "pickup"
                : interactStartTime > 0 && now >= interactStartTime && now < interactEndTime ? "interact"
                : hurtStartTime > 0 && hurtElapsed >= 0 && hurtElapsed < Player.HURT_ANIMATION_DURATION_MS ? "hurt"
                : player.isDashing() ? "dash"
                : player.isAttacking() ? "attack"
                : player.isMoving() ? "walk" : "idle";
        BufferedImage[] frames = switch (state) {
            case "pickup" -> pickupFrames;
            case "interact" -> interactFrames;
            case "dash" -> animations.getFrames("player.dash");
            default -> animations.getFrames(spriteKey + "." + state);
        };
        int frameDuration = switch (state) {
            case "attack" -> PLAYER_ATTACK_FRAME_DURATION_MS;
            case "walk" -> PLAYER_WALK_FRAME_DURATION_MS;
            default -> PLAYER_IDLE_FRAME_DURATION_MS;
        };

        if (frames != null && frames.length > 0) {
            int lastFrame = frames.length - 1;
            int frameIndex = switch (state) {
                case "death" -> (int) Math.min(deathElapsedMs / PLAYER_DEATH_FRAME_DURATION_MS, lastFrame);
                case "pickup" -> (int) ((now - pickupStartTime) / PLAYER_PICKUP_FRAME_DURATION_MS);
                case "interact" -> (int) ((now - interactStartTime) / PLAYER_INTERACT_FRAME_DURATION_MS);
                case "hurt" -> Math.min((int) (hurtElapsed * frames.length / Player.HURT_ANIMATION_DURATION_MS), lastFrame);
                case "dash" -> Math.min((int) ((now - player.getDashStartTime()) * frames.length / Player.DASH_DURATION_MS), lastFrame);
                case "attack" -> Math.min((int) ((now - player.getAttackAnimationStartTime()) / frameDuration), lastFrame);
                default -> (int) ((now / frameDuration) % frames.length);
            };
            BufferedImage frame = frames[frameIndex];
            int referenceHeight = player.isDead() ? frames[0].getHeight() : frame.getHeight();
            float scale = (float) h / referenceHeight;
            int drawHeight = Math.round(frame.getHeight() * scale);
            int drawWidth = Math.round(frame.getWidth() * scale);
            int drawX = x + (w - drawWidth) / 2;
            int drawY = y + h - drawHeight;

            if (spriteKey.equals("player_bat")) {
                float[] bodyOffsets = switch (state) {
                    case "idle" -> BAT_IDLE_BODY_OFFSETS;
                    case "walk" -> BAT_WALK_BODY_OFFSETS;
                    case "attack" -> BAT_ATTACK_BODY_OFFSETS;
                    case "hurt" -> BAT_HURT_BODY_OFFSETS;
                    default -> null;
                };
                if (bodyOffsets != null && frameIndex < bodyOffsets.length) {
                    float bodyOffset = bodyOffsets[frameIndex] * drawHeight;
                    float bodyCenter = drawWidth / 2f + (player.isFacingLeft() ? -bodyOffset : bodyOffset);
                    drawX = Math.round(feet.x + feet.width / 2f - bodyCenter);
                }
            }
            int shadowW = Math.round(feet.width * 1.15f);
            int shadowH = Math.max(8, Math.round(shadowW * 0.35f));
            renderContactShadow(g2, feet.x + feet.width / 2, feet.y + feet.height + 2, shadowW, shadowH);

            if (player.isFacingLeft()) {
                g2.drawImage(frame, drawX + drawWidth, drawY, -drawWidth, drawHeight, null);
            } else {
                g2.drawImage(frame, drawX, drawY, drawWidth, drawHeight, null);
            }
        } else {
            g2.setColor(new Color(52, 152, 219));
            g2.fillOval(x, y, w, h);
        }
    }
    private void renderProjectiles(Graphics2D g2, List<Projectile> projectiles) {
        g2.setColor(new Color(255, 220, 90));
        for (Projectile projectile : projectiles) {
            if (projectile.isActive()) {
                Rectangle bounds = projectile.getBounds();
                g2.fillOval(bounds.x, bounds.y, bounds.width, bounds.height);
            }
        }

        for (Projectile projectile : projectiles) {
            if (projectile.isActive()) {
                Rectangle b = projectile.getBounds();
                renderContactShadow(g2, b.x + b.width / 2, b.y + b.height + 16, b.width + 4, Math.max(4, b.height / 2));
                g2.setColor(new Color(255, 220, 90));
                g2.fillOval(b.x, b.y, b.width, b.height);
            }
        }

    }

    private void renderEnemyProjectiles(Graphics2D g2, List<Projectile> enemyProjectiles) {
        if (enemyProjectiles == null) return;
        for (Projectile projectile : enemyProjectiles) {
            if (projectile == null || !projectile.isActive()) continue;
            Rectangle b = projectile.getBounds();
            if (projectile.getKind() == Projectile.Kind.BULLET) {
                g2.setColor(new Color(255, 220, 90));
                g2.fillOval(b.x, b.y, b.width, b.height);
                continue;
            }
            Graphics2D ag = (Graphics2D) g2.create();
            try {
                ag.setColor(new Color(50, 255, 50, 70));
                ag.fillOval(b.x - 5, b.y - 5, b.width + 10, b.height + 10);
                ag.setColor(new Color(80, 220, 30));
                ag.fillOval(b.x, b.y, b.width, b.height);
                ag.setColor(new Color(190, 255, 80));
                ag.fillOval(b.x + 3, b.y + 3, Math.max(2, b.width - 6), Math.max(2, b.height - 6));
            } finally {
                ag.dispose();
            }
        }
    }

    private void renderRoomEffects(Graphics2D g2, List<RoomEffect> roomEffects) {
        if (roomEffects == null) return;
        for (RoomEffect effect : roomEffects) {
            if (effect == null || effect.isExpired()) continue;
            Graphics2D graphics = (Graphics2D) g2.create();
            try {
                effect.render(graphics);
            } finally {
                graphics.dispose();
            }
        }
    }

    private void renderEnemy(Graphics2D g2, Enemy enemy) {
        int x = (int) enemy.getX();
        int y = (int) enemy.getY();
        int w = enemy.getWidth();
        int h = enemy.getHeight();
        String key = enemy.getSpriteKey();

        int shadowW = Math.round(w * 0.65f);
        int shadowH = Math.max(8, Math.round(shadowW * 0.35f));
        renderContactShadow(g2, x + w / 2, y + h - 3, shadowW, shadowH);

        if (key != null) {
            String state = enemy.getAnimState();
            BufferedImage[] frames = animations.getFrames(key + "." + state);
            if (frames == null) {
                frames = animations.getFrames(key + ".idle");
            }
            if (frames != null && frames.length > 0) {
                int frameIndex = enemy.resolveAnimFrameIndex(state, frames.length);
                Composite previousComposite = g2.getComposite();
                if (enemy instanceof Boss boss && boss.isHitFlashing()) {
                    g2.setComposite(AlphaComposite.SrcOver.derive(0.55f));
                }
                if (enemy.getFacingX() >= 0) {
                    g2.drawImage(frames[frameIndex], x, y, w, h, null);
                } else {
                    g2.drawImage(frames[frameIndex], x + w, y, -w, h, null);
                }
                g2.setComposite(previousComposite);
                return;
            }
        }
        // Vẽ thân Enemy (khối đỏ)
        g2.setColor(new Color(231, 76, 60));
        g2.fillOval(x, y, w, h);
        renderFacingMarker(g2, enemy);
    }

    private void renderHitbox(Graphics2D g2, Enemy enemy) {
        double radius = enemy.getHitboxRadius();
        double diameter = radius * 2;
        double centerX = enemy.getCenterX();
        double centerY = enemy.getCenterY();
        Ellipse2D hitbox = new Ellipse2D.Double(
                centerX - radius, centerY - radius, diameter, diameter);

        Graphics2D debug = (Graphics2D) g2.create();
        try {
            debug.setColor(new Color(255, 230, 0, 28));
            debug.fill(hitbox);
            debug.setColor(Color.YELLOW);
            debug.setStroke(new BasicStroke(2f));
            debug.draw(hitbox);
        } finally {
            debug.dispose();
        }
    }

    private void renderPlayerHitboxes(Graphics2D g2, Player player) {
        Graphics2D debug = (Graphics2D) g2.create();
        try {
            Rectangle movementBounds = player.getMovementBounds();
            Rectangle hurtBounds = player.getHurtBounds();

            debug.setStroke(new BasicStroke(2f));
            debug.setColor(new Color(52, 220, 255, 210));
            debug.draw(movementBounds);
            debug.setColor(new Color(255, 80, 80, 220));
            debug.draw(hurtBounds);
        } finally {
            debug.dispose();
        }
    }

    private void renderBatHitbox(Graphics2D g2, Player player) {
        if (!(player.getCurrentWeapon() instanceof Bat bat)) {
            return;
        }
        Rectangle hitbox = bat.getHitbox(player);
        Graphics2D debug = (Graphics2D) g2.create();
        try {
            if (player.isAttacking()) {
                debug.setColor(new Color(255, 150, 40, 50));
                debug.fill(hitbox);
            }
            debug.setColor(new Color(255, 150, 40, 230));
            debug.setStroke(new BasicStroke(2f));
            debug.draw(hitbox);
        } finally {
            debug.dispose();
        }
    }

    private void renderDetectionRange(Graphics2D g2, Combatant combatant, double range,
                                      Color fillColor, Color outlineColor, int camX, int camY) {
        if (Double.isNaN(range) || range < 0) {
            return;
        }

        Graphics2D debug = (Graphics2D) g2.create();
        try {
            debug.setStroke(new BasicStroke(2f));
            if (Double.isInfinite(range)) {
                Rectangle viewport = new Rectangle(
                        camX, camY, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
                debug.setColor(fillColor);
                debug.fillRect(viewport.x, viewport.y, viewport.width, viewport.height);
                debug.setColor(outlineColor);
                debug.drawRect(viewport.x + 1, viewport.y + 1,
                        Math.max(0, viewport.width - 3), Math.max(0, viewport.height - 3));
                return;
            }

            double centerX = combatant.getCenterX();
            double centerY = combatant.getCenterY();
            double diameter = range * 2;
            Ellipse2D detectionArea = new Ellipse2D.Double(
                    centerX - range, centerY - range, diameter, diameter);
            debug.setColor(fillColor);
            debug.fill(detectionArea);
            debug.setColor(outlineColor);
            debug.draw(detectionArea);
        } finally {
            debug.dispose();
        }
    }

    private void renderFacingMarker(Graphics2D g2, Combatant combatant) {
        double centerX = combatant.getX() + combatant.getWidth() / 2.0;
        double centerY = combatant.getY() + combatant.getHeight() / 2.0;
        double markerOffset = Math.min(combatant.getWidth(), combatant.getHeight()) * 0.25;
        double markerCenterX = centerX + combatant.getFacingX() * markerOffset;
        double markerCenterY = centerY + combatant.getFacingY() * markerOffset;
        int eyeSize = Math.max(6, Math.min(combatant.getWidth(), combatant.getHeight()) / 5);
        int pupilSize = Math.max(3, eyeSize / 2);

        g2.setColor(Color.WHITE);
        g2.fillOval((int) Math.round(markerCenterX - eyeSize / 2.0),
                (int) Math.round(markerCenterY - eyeSize / 2.0), eyeSize, eyeSize);
        g2.setColor(Color.BLACK);
        g2.fillOval(
                (int) Math.round(markerCenterX + combatant.getFacingX() * eyeSize * 0.15 - pupilSize / 2.0),
                (int) Math.round(markerCenterY + combatant.getFacingY() * eyeSize * 0.15 - pupilSize / 2.0),
                pupilSize, pupilSize);
    }

    private static final Color WALL_COLOR = new Color(37, 37, 37);
    private static final Color FLOOR_COLOR = new Color(82, 82, 82);
    private static final Color DOOR_OPEN_COLOR = new Color(20, 20, 25);
    private static final Color DOOR_CLOSED_COLOR = new Color(139, 128, 0);

    private void renderRoom(Graphics2D g2, Room room) {
        int tileSize = Room.TILE_SIZE;
        BufferedImage portalImg = getCachedImage(portalSpritePath);

        for (int x = 0; x < room.getWidth(); x++) {
            for (int y = 0; y < room.getHeight(); y++) {
                TileType type = room.getTile(x, y);
                int px = x * tileSize;
                int py = y * tileSize;

                switch (type) {
                    case WALL -> renderWallTile(g2, room, x, y, px, py, tileSize);

                    case FLOOR, DOOR_OPEN, PORTAL -> {
                        if (type == TileType.PORTAL && portalImg == null) {
                            g2.setColor(new Color(125, 80, 180));
                            g2.fillRect(px, py, tileSize, tileSize);
                            break;
                        }
                        String floorOverride = room.getFloorTileOverride(x, y);
                        BufferedImage overrideImg = floorOverride != null ? getCachedImage(floorOverride) : null;
                        if (overrideImg != null) {
                            g2.drawImage(overrideImg, px, py, tileSize, tileSize, null);
                            if (floorOverride.contains("carpet") || floorOverride.contains("concrete")) {
                                renderFloorVariation(g2, room, x, y, px, py, tileSize);
                            }
                        } else if (basefloorImage != null) {
                            g2.drawImage(basefloorImage, px, py, tileSize, tileSize, null);
                            renderFloorVariation(g2, room, x, y, px, py, tileSize);
                        } else {
                            g2.setColor(FLOOR_COLOR);
                            g2.fillRect(px, py, tileSize, tileSize);
                        }
                    }
                    case DOOR_CLOSED -> {
                        if (doorClosedImage != null) {
                            g2.drawImage(doorClosedImage, px, py, tileSize, tileSize, null);
                        } else {
                            g2.setColor(DOOR_CLOSED_COLOR);
                            g2.fillRect(px, py, tileSize, tileSize);
                        }
                    }
                    case VOID -> { }
                }
            }
        }
        renderDecals(g2, room.getWallDecals());

        // The portal spans the four center tiles set by Room.spawnPortal().
        int centerX = room.getWidth() / 2;
        int centerY = room.getHeight() / 2;
        if (portalImg != null && room.getTile(centerX, centerY) == TileType.PORTAL) {
            g2.drawImage(portalImg, (centerX - 1) * tileSize, (centerY - 1) * tileSize,
                    2 * tileSize, 2 * tileSize, null);
        }
    }
    private boolean isWalkable(Room room, int x, int y) {
        if (room == null || x < 0 || x >= room.getWidth() || y < 0 || y >= room.getHeight()) {
            return false;
        }
        TileType type = room.getTile(x, y);
        return type == TileType.FLOOR || type == TileType.DOOR_OPEN || type == TileType.DOOR_CLOSED || type == TileType.PORTAL;
    }

    private boolean isLowerWallBorder(Room room, int x, int y) {
        if (room == null || x < 0 || x >= room.getWidth() || y < 0 || y >= room.getHeight()) {
            return false;
        }
        return room.getTile(x, y) == TileType.WALL
                && isWalkable(room, x, y - 1)
                && !isWalkable(room, x, y + 1);
    }

    private boolean isForegroundLowerWallTile(Room room, int x, int y) {
        if (room == null || x < 0 || x >= room.getWidth() || y < 0 || y >= room.getHeight()) {
            return false;
        }
        if (room.getTile(x, y) != TileType.WALL || isWalkable(room, x, y + 1)) {
            return false;
        }
        if (isLowerWallBorder(room, x, y)) {
            return true;
        }
        boolean surroundedByWalls = !isWalkable(room, x, y - 1)
                && !isWalkable(room, x - 1, y)
                && !isWalkable(room, x + 1, y);
        return surroundedByWalls
                && (isLowerWallBorder(room, x, y - 1)
                || isLowerWallBorder(room, x - 1, y)
                || isLowerWallBorder(room, x + 1, y));
    }

    private void renderForegroundLowerWalls(Graphics2D g2, Room room) {
        int tileSize = Room.TILE_SIZE;
        for (int x = 0; x < room.getWidth(); x++) {
            for (int y = 0; y < room.getHeight(); y++) {
                if (isForegroundLowerWallTile(room, x, y)) {
                    renderWallTile(g2, room, x, y, x * tileSize, y * tileSize, tileSize);
                } else if (y == room.getHeight() - 1 && room.getTile(x, y) == TileType.DOOR_CLOSED) {
                    int px = x * tileSize;
                    int py = y * tileSize;
                    if (doorClosedImage != null) {
                        g2.drawImage(doorClosedImage, px, py, tileSize, tileSize, null);
                    } else {
                        g2.setColor(DOOR_CLOSED_COLOR);
                        g2.fillRect(px, py, tileSize, tileSize);
                    }
                }
            }
        }
    }

    private void renderWallTile(Graphics2D g2, Room room, int x, int y, int px, int py, int tileSize) {
        int w = room.getWidth();
        int h = room.getHeight();
        int padX = room.getPadX();
        int padY = room.getPadY();

        BufferedImage img = null;
        boolean interiorFacade = false;
        boolean openNorth = isWalkable(room, x, y - 1);
        boolean openSouth = isWalkable(room, x, y + 1);
        boolean openWest = isWalkable(room, x - 1, y) || (y >= padY + 1 && y <= padY + 3 && x == w - padX - 2);
        boolean openEast = isWalkable(room, x + 1, y) || (y >= padY + 1 && y <= padY + 3 && x == padX + 1);

        Direction sideDir = (x <= padX + 1) ? Direction.WEST : Direction.EAST;
        int doorY = room.getDoorOffset(sideDir);
        String wallOverride = room.getWallTileOverride(x, y);

        // 1. North Wall Decorative Wallpaper Stack (shifted by padY and padX)
        if (y >= padY + 1 && y <= padY + 3 && x >= padX + 2 && x <= w - padX - 3) {
            if (wallOverride != null) {
                img = getCachedImage(wallOverride);
            }
            if (img == null) {
            int relY = y - padY;
            switch (relY) {
                case 1 -> img = wallTopRimImage != null ? wallTopRimImage : wallBorderTopImage;
                case 2 -> img = basewallImage;
                case 3 -> img = wallBotRimImage;
            }
        }
        }
        // Extended West/East Hallway Wallpaper Rims (all the way to x = 0 and x = w - 1)
        else if (((x <= padX + 1) || (x >= w - padX - 2))
                && (y == doorY - 3 || y == doorY - 2)
                && isWalkable(room, x, doorY)) {
            if (y == doorY - 3) img = wallTopRimImage;
            else if (y == doorY - 2) img = wallBotRimImage;
        }
        // 2. Interior 2.5D Structural Pillars & Partitions (south-facing wallpaper facade)
        else if (x >= padX + 2 && x <= w - padX - 3 && y >= padY + 4 && y <= h - padY - 3
                && openSouth && !openNorth) {
            img = wallOverride != null ? getCachedImage(wallOverride) : wallBotRimImage;
            interiorFacade = true;
        } else if (x >= padX + 2 && x <= w - padX - 3 && y >= padY + 4 && y <= h - padY - 3
                && !openSouth && !openNorth && isWalkable(room, x, y + 2)) {
            img = wallOverride != null ? getCachedImage(wallOverride) : basewallImage;
            interiorFacade = true;
        } else {
            // 3. Autotiling / Neighbor Checking (perimeter walls & upper pillar caps)
            if (openNorth && openWest)      img = wallCornerTopLeftImage;
            else if (openNorth && openEast) img = wallCornerTopRightImage;
            else if (openSouth && openWest) img = wallCornerBottomLeftImage;
            else if (openSouth && openEast) img = wallCornerBottomRightImage;
            else if (openWest)              img = wallBorderLeftImage;
            else if (openEast)              img = wallBorderRightImage;
            else if (openNorth)             img = wallBorderTopImage;
            else if (openSouth)             img = wallBorderBottomImage;
        }

        if (img != null) {
            g2.drawImage(img, px, py, tileSize, tileSize, null);
            if (interiorFacade) {
                g2.setColor(new Color(0, 0, 0, 75));
                if (openWest) {
                    g2.fillRect(px, py, 3, tileSize);
                }
                if (openEast) {
                    g2.fillRect(px + tileSize - 3, py, 3, tileSize);
                }
            }
        } else {
            g2.setColor(Color.BLACK);
            g2.fillRect(px, py, tileSize, tileSize);
        }
    }

    private void initShadowSprites() {
        // 1. Soft oval contact shadow (for entities and bullet)
        contactShadowImage = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D sg = contactShadowImage.createGraphics();
        sg.setPaint(new RadialGradientPaint(
                32f, 16f, 32f,
                new float[]{0f, 0.55f, 1f},
                new Color[]{
                        new Color(0, 0, 0, 140),
                        new Color(0, 0, 0, 75),
                        new Color(0, 0, 0, 0)
                }
        ));

        sg.scale(1.0, 0.5);
        sg.fillOval(0, 0, 64, 64);
        sg.dispose();
        // 2. Wall-to-floor ambient occlusion
        int ts = Room.TILE_SIZE;
        aoNorthImage = createGradientStrip(ts, 18, 0, 0, 0, 18, 125);   // strongest
        aoWestImage  = createGradientStrip(12, ts, 0, 0, 12, 0, 85);    // medium
        aoEastImage  = createGradientStrip(12, ts, 12, 0, 0, 0, 85);    // medium
        aoSouthImage = createGradientStrip(ts, 8,  0, 8, 0, 0, 60);     // subtle
    }
    private BufferedImage createGradientStrip(int w, int h, int x1, int y1, int x2, int y2, int maxAlpha) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setPaint(new GradientPaint(x1, y1, new Color(0, 0, 0, maxAlpha), x2, y2, new Color(0, 0, 0, 0)));
        g.fillRect(0, 0, w, h);
        g.dispose();
        return img;
    }

    private void renderContactShadow(Graphics2D g2, int centerX, int footY, int width, int height) {
        g2.drawImage(contactShadowImage, centerX - width / 2, footY - height / 2, width, height, null);
    }

    private void renderWallAmbientOcclusion(Graphics2D g2, Room room) {
        int ts = Room.TILE_SIZE;

        for (int x = 0; x < room.getWidth(); x++) {
            for (int y = 0; y < room.getHeight(); y++) {
                if (!isWalkable(room, x, y)) continue;

                int px = x * ts;
                int py = y * ts;

                if (!isWalkable(room, x, y - 1)) {
                    g2.drawImage(aoNorthImage, px, py, null);
                }
                if (!isWalkable(room, x - 1, y)) {
                    g2.drawImage(aoWestImage, px, py, null);
                }
                if (!isWalkable(room, x + 1, y)) {
                    g2.drawImage(aoEastImage, px + ts - aoEastImage.getWidth(), py, null);
                }
                if (!isWalkable(room, x, y + 1)) {
                    g2.drawImage(aoSouthImage, px, py + ts - aoSouthImage.getHeight(), null);
                }
            }
        }
    }

    private void renderDecals(Graphics2D g2, List<RoomDecal> decals) {
        if (decals == null || decals.isEmpty()) {
            return;
        }
        Composite oldComp = g2.getComposite();
        for (RoomDecal decal : decals) {
            BufferedImage img = getCachedImage(decal.spritePath());
            if (img == null) {
                continue;
            }
            if (decal.alpha() < 0.99f) {
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, decal.alpha()));
            } else {
                g2.setComposite(oldComp);
            }
            drawDecalImage(g2, img, decal);
        }
        g2.setComposite(oldComp);
    }

    private BufferedImage getCachedImage(String path) {
        if (path == null) {
            return null;
        }
        if (path.toLowerCase(Locale.ROOT).endsWith(".gif")) {
            BufferedImage[] frames = gifCache.computeIfAbsent(path, this::loadGifFrames);
            if (frames != null && frames.length > 0) {
                int idx = (int) ((System.currentTimeMillis() / ENV_GIF_FRAME_DURATION_MS) % frames.length);
                return frames[idx];
            }
            return null;
        }
        return decalCache.computeIfAbsent(path, p -> {
            BufferedImage raw = AssetLoader.loadImage(p);
            if (raw != null && needsFloor1FloorTint(p)) {
                return applyRgbTint(raw, floor1TintR, floor1TintG, floor1TintB);
            }
            if (raw != null && p.startsWith("/floor1/tiles_addon/wall_wallpaper_")) {
                return harmonizeFloor1WallTile(raw);
            }
            return raw;
        });
    }

    private boolean needsFloor1FloorTint(String path) {
        if (!path.startsWith("/floor1/")) {
            return false;
        }
        if (path.startsWith("/floor1/tiles/tile_floor_") && !path.endsWith("tile_floor_backrooms.png")) {
            return true;
        }
        return path.startsWith("/floor1/tiles_addon/tile_floor_")
                && !path.contains("damp_carpet")
                && !path.contains("stain_mold");
    }

    /** Derives the RGB tint ratio between Floor 1's mustard base carpet and its neutral beige variants. */
    private void calibrateFloor1PaletteTint(BufferedImage backroomsTile) {
        BufferedImage cleanTile = AssetLoader.loadImage("/floor1/tiles/tile_floor_clean.png");
        if (cleanTile == null) {
            return;
        }
        double[] baseAvg = sampleAverageRgb(backroomsTile);
        double[] cleanAvg = sampleAverageRgb(cleanTile);
        if (cleanAvg[0] > 1 && cleanAvg[1] > 1 && cleanAvg[2] > 1) {
            floor1TintR = (float) Math.max(0.4, Math.min(1.1, baseAvg[0] / cleanAvg[0]));
            floor1TintG = (float) Math.max(0.4, Math.min(1.1, baseAvg[1] / cleanAvg[1]));
            floor1TintB = (float) Math.max(0.3, Math.min(1.1, baseAvg[2] / cleanAvg[2]));
        }
    }

    private static double[] sampleAverageRgb(BufferedImage img) {
        long r = 0, g = 0, b = 0, count = 0;
        int stepX = Math.max(1, img.getWidth() / 16);
        int stepY = Math.max(1, img.getHeight() / 16);
        for (int y = stepY / 2; y < img.getHeight(); y += stepY) {
            for (int x = stepX / 2; x < img.getWidth(); x += stepX) {
                int argb = img.getRGB(x, y);
                if (((argb >>> 24) & 0xFF) < 200) continue;
                r += (argb >>> 16) & 0xFF;
                g += (argb >>> 8) & 0xFF;
                b += argb & 0xFF;
                count++;
            }
        }
        return count == 0 ? new double[]{255, 255, 255}
                : new double[]{(double) r / count, (double) g / count, (double) b / count};
    }

    private static BufferedImage applyRgbTint(BufferedImage src, float rm, float gm, float bm) {
        int w = src.getWidth();
        int h = src.getHeight();
        BufferedImage tinted = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = src.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                if (a == 0) {
                    continue;
                }
                int r = Math.min(255, Math.round(((argb >>> 16) & 0xFF) * rm));
                int g = Math.min(255, Math.round(((argb >>> 8) & 0xFF) * gm));
                int b = Math.min(255, Math.round((argb & 0xFF) * bm));
                tinted.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
            }
        }
        return tinted;
    }

    /** Matches Floor 1 addon wallpaper brightness & removes its top ceiling-trim bar so row-3 joins cleanly. */
    private static BufferedImage harmonizeFloor1WallTile(BufferedImage src) {
        int w = src.getWidth();
        int h = src.getHeight();
        int trimRows = Math.max(1, h / 14);
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            int srcY = y < trimRows ? trimRows : y;
            for (int x = 0; x < w; x++) {
                int argb = src.getRGB(x, srcY);
                int a = (argb >>> 24) & 0xFF;
                if (a == 0) continue;
                int r = Math.min(255, Math.round(((argb >>> 16) & 0xFF) * 0.84f));
                int g = Math.min(255, Math.round(((argb >>> 8) & 0xFF) * 0.84f));
                int b = Math.min(255, Math.round((argb & 0xFF) * 0.78f));
                out.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
            }
        }
        return out;
    }

    /** Tints only the neutral beige carpet pixels of tile_portal_noclip.gif, leaving the vibrant glitch rift intact. */
    private static BufferedImage harmonizeNoclipPortalFrame(BufferedImage src, float rm, float gm, float bm) {
        int w = src.getWidth();
        int h = src.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = src.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                if (a == 0) continue;
                int r = (argb >>> 16) & 0xFF;
                int g = (argb >>> 8) & 0xFF;
                int b = argb & 0xFF;
                boolean isBeigeBg = r > 120 && g > 110 && r >= b && Math.abs(r - g) < 28 && (r - b) < 55;
                if (isBeigeBg) {
                    r = Math.min(255, Math.round(r * rm));
                    g = Math.min(255, Math.round(g * gm));
                    b = Math.min(255, Math.round(b * bm));
                }
                out.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
            }
        }
        return out;
    }

    private BufferedImage[] loadGifFrames(String path) {
        String resourcePath = path.startsWith("/") ? path : "/" + path;
        try (InputStream stream = openEnvAssetStream(resourcePath);
             ImageInputStream imageStream = stream != null ? ImageIO.createImageInputStream(stream) : null) {
            if (imageStream == null) {
                BufferedImage fallback = AssetLoader.loadImage(path);
                return fallback != null ? new BufferedImage[]{fallback} : new BufferedImage[0];
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageStream);
            if (!readers.hasNext()) {
                BufferedImage fallback = AssetLoader.loadImage(path);
                return fallback != null ? new BufferedImage[]{fallback} : new BufferedImage[0];
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(imageStream, false, false);
                int count = reader.getNumImages(true);
                List<BufferedImage> frames = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    BufferedImage frame = reader.read(i);
                    if (path.contains("tile_portal_noclip")) {
                        frame = harmonizeNoclipPortalFrame(frame, floor1TintR, floor1TintG, floor1TintB);
                    }
                    frames.add(frame);
                }
                return frames.toArray(new BufferedImage[0]);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            System.err.println("Cannot load GIF asset " + path + ": " + e.getMessage());
            BufferedImage fallback = AssetLoader.loadImage(path);
            return fallback != null ? new BufferedImage[]{fallback} : new BufferedImage[0];
        }
    }

    private InputStream openEnvAssetStream(String resourcePath) throws IOException {
        InputStream resource = GameRenderer.class.getResourceAsStream(resourcePath);
        if (resource != null) {
            return resource;
        }
        File file = new File("assets", resourcePath.startsWith("/") ? resourcePath.substring(1) : resourcePath);
        return file.isFile() ? new FileInputStream(file) : null;
    }

    private void renderExperimentHud(Graphics2D g2, ExperimentController experiment, Room room) {
        Graphics2D hud = (Graphics2D) g2.create();
        try {
            hud.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            String progress = "Đã cắm " + experiment.getKeysInserted() + "/" + experiment.getKeysRequired();
            String carry = "Đang mang " + (experiment.isCarryingKey() ? "1 chìa khóa" : "0 chìa khóa");
            int panelWidth = Math.max(hud.getFontMetrics().stringWidth(progress),
                    hud.getFontMetrics().stringWidth(carry)) + 16;
            hud.setColor(new Color(10, 24, 32, 205));
            hud.fillRoundRect(10, 94, panelWidth, 39, 8, 8);
            hud.setColor(new Color(165, 220, 235));
            hud.drawString(progress, 18, 109);
            hud.drawString(carry, 18, 125);
            String name = null;
            if (!room.getSpecimenContainers().isEmpty()) {
                name = "Specimen Room · Phòng vật mẫu";
            } else if (room == experiment.getExitRoom()) {
                name = experiment.getTerminal().isUnlocked() ? "ACCESS GRANTED" : "Phòng thoát hiểm";
            }
            if (name != null) {
                int width = hud.getFontMetrics().stringWidth(name);
                int x = (MainGame.WINDOW_WIDTH - width) / 2;
                hud.setColor(new Color(10, 24, 32, 205));
                hud.fillRoundRect(x - 9, 14, width + 18, 25, 7, 7);
                hud.setColor(new Color(200, 235, 245));
                hud.drawString(name, x, 31);
            }
        } finally {
            hud.dispose();
        }
    }

    private void renderExitTerminal(Graphics2D g2, ExperimentController experiment) {
        Graphics2D display = (Graphics2D) g2.create();
        try {
            boolean granted = experiment.getTerminal().isUnlocked();
            Color signal = granted ? new Color(130, 242, 186) : new Color(218, 191, 117);
            RoomProp terminal = experiment.getTerminal().getProp();
            int centerX = terminal.x() + terminal.width() / 2;
            String progress = experiment.getKeysInserted() + "/" + experiment.getKeysRequired();
            display.setFont(new Font(Font.MONOSPACED, Font.BOLD, 13));
            display.setColor(new Color(12, 24, 28));
            display.fillRoundRect(centerX - 18, terminal.y() + 18, 36, 19, 4, 4);
            display.setColor(signal);
            display.drawString(progress, centerX - display.getFontMetrics().stringWidth(progress) / 2,
                    terminal.y() + 32);
        } finally {
            display.dispose();
        }
    }

    private void renderExitSign(Graphics2D g2, WorldMap worldMap, Room room) {
        BufferedImage sign = getCachedImage("/floor3/props_addon/prop_exit_sign_green.png");
        if (sign == null) return;
        int tile = Room.TILE_SIZE;
        int width = 58;
        int height = Math.round((float) width * sign.getHeight() / sign.getWidth());
        for (Direction direction : room.getDoors().keySet()) {
            if (!worldMap.leadsToBoss(room, direction)) continue;
            int offset = room.getDoorOffset(direction) * tile + tile / 2;
            int x = switch (direction) {
                case NORTH, SOUTH -> offset - width / 2;
                case WEST -> tile / 3;
                case EAST -> room.getWidth() * tile - width - tile / 3;
            };
            int y = switch (direction) {
                case NORTH -> tile / 2;
                case SOUTH -> room.getHeight() * tile - height - tile / 2;
                case WEST, EAST -> offset - tile;
            };
            // Biển EXIT nằm trên đúng cửa mở bằng thiết bị, có thể đọc được trong bóng tối.
            g2.drawImage(sign, x, y, width, height, null);
            return;
        }
    }

    private void renderSpecimenContainer(Graphics2D g2, SpecimenContainer container, Rectangle bounds) {
        if (container.getState() == ContainerState.BROKEN) {
            BufferedImage[] frames = gifCache.computeIfAbsent(container.getBrokenSpritePath(), this::loadGifFrames);
            if (frames.length > 0) {
                BufferedImage frame = frames[container.getBrokenFrame(frames.length)];
                g2.drawImage(frame, bounds.x, bounds.y, bounds.width, bounds.height, null);
            }
            return;
        }

        BufferedImage idle = getCachedImage(container.getIdleSpritePath());
        if (idle == null) return;

        // Sheet vật mẫu có sẵn buồng kính, chia thành 5 cột và 2 hàng.
        int frame = container.getIdleFrame();
        int col = frame % 5;
        int row = frame / 5;
        g2.drawImage(idle, bounds.x, bounds.y, bounds.x + bounds.width, bounds.y + bounds.height,
                col * idle.getWidth() / 5, row * idle.getHeight() / 2,
                (col + 1) * idle.getWidth() / 5, (row + 1) * idle.getHeight() / 2, null);
    }

    private void renderEntitiesAndPropsYSorted(Graphics2D g2, Room room, Player player, long playerDeathElapsedMs) {
        record RenderEntry(int sortY, Runnable draw) {}
        List<RenderEntry> entries = new ArrayList<>();

        for (SpecimenContainer container : room.getSpecimenContainers()) {
            Rectangle bounds = container.getBounds();
            entries.add(new RenderEntry(bounds.y + bounds.height, () -> renderSpecimenContainer(g2, container, bounds)));
        }

        for (RoomProp prop : room.getProps()) {
            BufferedImage sprite = getCachedImage(prop.spriteKey());
            entries.add(new RenderEntry(prop.y() + prop.height(), () -> {
                int shadowW = Math.round(prop.width() * 0.9f);
                int shadowH = Math.max(8, Math.round(shadowW * 0.30f));
                renderContactShadow(g2, prop.x() + prop.width() / 2, prop.y() + prop.height() - 2, shadowW, shadowH);
                if (sprite != null) {
                    g2.drawImage(sprite, prop.x(), prop.y(), prop.width(), prop.height(), null);
                } else {
                    g2.setColor(new Color(95, 80, 65));
                    g2.fillRect(prop.x(), prop.y(), prop.width(), prop.height());
                }
            }));
        }

        for (Enemy enemy : room.getEnemies()) {
            if (enemy == null || enemy.isRemovable()) {
                continue;
            }
            int sortY = (int) Math.round(enemy.getY() + enemy.getHeight());
            entries.add(new RenderEntry(sortY, () -> {
                if (enemy instanceof Boss4 boss4) {
                    renderBoss4SafeZone(g2, boss4);
                    if (boss4.isSubmergedInWall()) {
                        renderBoss4WallShadow(g2, boss4);
                    } else {
                        renderEnemy(g2, boss4);
                    }
                    renderBoss4Arm(g2, boss4);
                } else {
                    renderEnemy(g2, enemy);
                }
            }));
        }

        if (player != null) {
            int sortY = (int) Math.round(player.getY() + player.getHeight());
            Rectangle playerBounds = player.getMovementBounds();
            boolean obscuredBySteam = room.getSteamHazards().stream().anyMatch(pipe -> pipe.isActiveAt(playerBounds));
            entries.add(new RenderEntry(sortY, () -> {
                if (!obscuredBySteam) {
                    renderPlayer(g2, player, playerDeathElapsedMs);
                    return;
                }

                Graphics2D obscured = (Graphics2D) g2.create();
                try {
                    obscured.setComposite(AlphaComposite.SrcOver.derive(0.45f));
                    renderPlayer(obscured, player, playerDeathElapsedMs);
                } finally {
                    obscured.dispose();
                }
            }));
        }

        entries.sort(Comparator.comparingInt(RenderEntry::sortY));
        for (RenderEntry entry : entries) {
            entry.draw().run();
        }
    }

    private void renderBoss4SafeZone(Graphics2D g2, Boss4 b4) {
        if (!b4.isSafeZoneActive()) return;
        Color oldColor = g2.getColor();
        int r = (int) b4.getSafeZoneRadius();
        g2.setColor(new Color(100, 200, 255, 55));
        g2.fillOval((int) b4.getSafeZoneX() - r, (int) b4.getSafeZoneY() - r, r * 2, r * 2);
        g2.setColor(oldColor);
    }

    private void renderBoss4WallShadow(Graphics2D g2, Boss4 b4) {
        Color oldColor = g2.getColor();
        int cx = (int) b4.getCenterX();
        int cy = (int) b4.getCenterY();
        int r = 24 + (int) (Math.sin(System.currentTimeMillis() / 120.0) * 5);
        g2.setColor(new Color(15, 10, 25, 150));
        g2.fillOval(cx - r, cy - r, r * 2, r * 2);
        g2.setColor(new Color(90, 20, 40, 180));
        g2.drawOval(cx - r, cy - r, r * 2, r * 2);
        g2.setColor(oldColor);
    }

    private void renderBoss4Arm(Graphics2D g2, Boss4 b4) {
        if (!b4.isArmActive()) return;
        Stroke oldStroke = g2.getStroke();
        Color oldColor = g2.getColor();
        int sx = (int) b4.getArmStartX();
        int sy = (int) b4.getArmStartY();
        int ex = (int) b4.getArmEndX();
        int ey = (int) b4.getArmEndY();
        g2.setColor(new Color(140, 40, 60, 180));
        g2.setStroke(new BasicStroke(12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(sx, sy, ex, ey);
        g2.setColor(new Color(25, 20, 35));
        g2.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(sx, sy, ex, ey);
        g2.fillOval(ex - 10, ey - 10, 20, 20);
        g2.setStroke(oldStroke);
        g2.setColor(oldColor);
    }

    private void drawDecalImage(Graphics2D g2, BufferedImage img, RoomDecal decal) {
        int x = decal.x();
        int y = decal.y();
        int w = decal.width();
        int h = decal.height();
        int rot = decal.rotationSteps() & 3;
        if (rot == 0 && !decal.flipX()) {
            g2.drawImage(img, x, y, w, h, null);
            return;
        }
        AffineTransform oldTx = g2.getTransform();
        g2.translate(x + w / 2.0, y + h / 2.0);
        if (rot != 0) {
            g2.rotate(rot * (Math.PI / 2.0));
        }
        if (decal.flipX()) {
            g2.scale(-1.0, 1.0);
        }
        g2.drawImage(img, -w / 2, -h / 2, w, h, null);
        g2.setTransform(oldTx);
    }




    /** Pre-bakes a soft organic carpet wear smudge to break up repeating floor tiles. */
    private BufferedImage createFloorWearPatch(int size) {
        BufferedImage patch = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = patch.createGraphics();
        float center = size / 2.0f;
        g.setPaint(new RadialGradientPaint(
                center, center, center,
                new float[]{0f, 0.55f, 1f},
                new Color[]{
                        new Color(18, 14, 5, 34),
                        new Color(18, 14, 5, 16),
                        new Color(18, 14, 5, 0)
                }
        ));
        g.fillOval(0, 0, size, size);
        g.dispose();
        return patch;
    }

    /** Adds deterministic per-tile shade variation and cross-seam wear patches to break the flat grid. */
    private void renderFloorVariation(Graphics2D g2, Room room, int x, int y, int px, int py, int tileSize) {
        int h = (x + room.getGridX() * 31) * 73856093 ^ (y + room.getGridY() * 31) * 19349663;
        int mod = Math.floorMod(h, 100);

        if (mod < 30) {
            int alpha = 8 + (mod % 12);
            g2.setColor(new Color(18, 14, 6, alpha));
            g2.fillRect(px, py, tileSize, tileSize);
        }

        if (floorWearPatch != null && mod >= 88) {
            int ox = ((h >>> 8) & 15) - 8;
            int oy = ((h >>> 12) & 15) - 8;
            g2.drawImage(floorWearPatch, px - 8 + ox, py - 8 + oy, null);
        }
    }

    private static BufferedImage rotate90Clockwise(BufferedImage src) {
        int width = src.getWidth();
        int height = src.getHeight();

        int type = (src.getType() == 0) ? BufferedImage.TYPE_INT_ARGB : src.getType();
        BufferedImage dest = new BufferedImage(height, width, type);

        AffineTransform transform = new AffineTransform();
        transform.translate(height, 0);
        transform.rotate(Math.PI / 2);

        AffineTransformOp op = new AffineTransformOp(transform, AffineTransformOp.TYPE_BILINEAR);
        return op.filter(src, dest);
    }

    public LightSystem getLightSystem() { return lightSystem; }

    public void triggerRoomTransitionVfx() {
        roomTransitionElapsedSec = 0.0;
        roomTransitionRemainingSec = ROOM_TRANSITION_DURATION_SEC;
    }

    public void clearRoomTransitionVfx() {
        roomTransitionElapsedSec = 0.0;
        roomTransitionRemainingSec = 0.0;
    }

    public boolean isRoomTransitionVfxActive() {
        return roomTransitionRemainingSec > 0.0;
    }

    public void updateVfx(double deltaSeconds) {
        if (roomTransitionRemainingSec <= 0.0 || deltaSeconds <= 0.0) {
            return;
        }
        roomTransitionElapsedSec += deltaSeconds;
        roomTransitionRemainingSec = Math.max(0.0, roomTransitionRemainingSec - deltaSeconds);
    }

    private BufferedImage[] loadVhsGrainFrames() {
        List<BufferedImage> loaded = new ArrayList<>(VHS_GRAIN_FRAME_COUNT);
        for (int i = 0; i < VHS_GRAIN_FRAME_COUNT; i++) {
            BufferedImage frame = AssetLoader.loadImage("/vfx/overlays/vfx_vhs_grain_" + i + ".png");
            if (frame != null) {
                loaded.add(frame);
            }
        }
        return loaded.toArray(new BufferedImage[0]);
    }

    private void renderRoomTransitionVfx(Graphics2D g2) {
        if (roomTransitionRemainingSec <= 0.0 || vhsGrainFrames.length == 0) {
            return;
        }

        double progress = Math.min(1.0, roomTransitionElapsedSec / ROOM_TRANSITION_DURATION_SEC);
        float fade = (float) Math.pow(1.0 - progress, 1.25);
        int frameIndex = (int) (roomTransitionElapsedSec / VHS_FRAME_DURATION_SEC) % vhsGrainFrames.length;
        BufferedImage frame = vhsGrainFrames[frameIndex];

        Graphics2D vfxG = (Graphics2D) g2.create();
        try {
            // Brief VHS tape-cut dip at the start of the room change
            int dipAlpha = (int) Math.round(110.0 * Math.pow(1.0 - progress, 2.2));
            if (dipAlpha > 0) {
                vfxG.setColor(new Color(8, 10, 8, Math.min(255, dipAlpha)));
                vfxG.fillRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
            }

            // Primary VHS grain + tracking bar pass
            vfxG.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, fade))));
            vfxG.drawImage(frame, 0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, null);

            // Secondary boosted grain pass so static and tracking bar read clearly across bright/dark rooms
            float boostAlpha = Math.max(0f, Math.min(1f, fade * 0.85f));
            if (boostAlpha > 0.05f) {
                int jitterX = progress < 0.4 ? (frameIndex % 2 == 0 ? -3 : 3) : 0;
                vfxG.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, boostAlpha));
                vfxG.drawImage(frame, jitterX, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, null);
            }
        } finally {
            vfxG.dispose();
        }
    }
    private BufferedImage[] loadCustomFrames(String prefix, int frameCount) {
    if (prefix == null || frameCount <= 0) return null;
    String key = prefix + "#" + frameCount;
    if (customSpriteCache.containsKey(key)) {
        BufferedImage[] cached = customSpriteCache.get(key);
        return cached.length > 0 ? cached : null;
    }

    BufferedImage[] frames = new BufferedImage[frameCount];
    String cleanPrefix = prefix.startsWith("/") ? prefix : "/" + prefix;

    for (int i = 0; i < frameCount; i++) {
        String p1 = cleanPrefix + "_" + i + ".png";
        String p2 = String.format("%s_%02d.png", cleanPrefix, i + 1);
        BufferedImage img = readSingleImage(p1);
        if (img == null) {
            img = readSingleImage(p2);
        }
        if (img == null) {
            customSpriteCache.put(key, new BufferedImage[0]);
            return null;
        }
        frames[i] = img;
    }

    customSpriteCache.put(key, frames);
    return frames;
}

private BufferedImage readSingleImage(String cleanPath) {
    try (java.io.InputStream is = getClass().getResourceAsStream(cleanPath)) {
        if (is != null) {
            return javax.imageio.ImageIO.read(is);
        }
    } catch (java.io.IOException ignored) {
    }
    java.io.File file = new java.io.File("assets", cleanPath.substring(1));
    if (file.exists()) {
        try {
            return javax.imageio.ImageIO.read(file);
        } catch (java.io.IOException ignored) {
        }
    }
    return null;
}

    private void renderCombatTelegraphs(Graphics2D g2, Room room, Player player) {
        if (room == null) {
            return;
        }
        Graphics2D tg = (Graphics2D) g2.create();
        try {
            tg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (Enemy enemy : room.getEnemies()) {
                if (enemy == null || enemy.isDead()) {
                    continue;
                }
                if (enemy instanceof Boss1 b1) {
                    renderBoss1Telegraph(tg, b1);
                } else if (enemy instanceof Boss2 b2) {
                    renderBoss2Telegraph(tg, b2);
                } else if (enemy instanceof Boss4 b4) {
                    renderBoss4Telegraph(tg, b4, player);
                } else if (enemy instanceof ScaldHound hound && hound.isTelegraphingSteam()) {
                    renderScaldHoundTelegraph(tg, hound);
                }
            }
        } finally {
            tg.dispose();
        }
    }

    private void renderBoss1Telegraph(Graphics2D tg, Boss1 b1) {
        double cx = b1.getCenterX();
        double cy = b1.getCenterY();
        if (b1.isDashWindup()) {
            double progress = b1.getWindupProgress();
            double dirX = b1.getLockedDirX();
            double dirY = b1.getLockedDirY();
            double len = b1.getDashPreviewLength();
            double angle = Math.atan2(dirY, dirX);
            Graphics2D laneG = (Graphics2D) tg.create();
            try {
                laneG.translate(cx, cy);
                laneG.rotate(angle);
                int halfW = 26;
                int fillLen = (int) Math.round(len * progress);
                laneG.setColor(new Color(235, 70, 45, 55));
                laneG.fillRect(0, -halfW, (int) len, halfW * 2);
                laneG.setColor(new Color(255, 165, 65, 115));
                laneG.fillRect(0, -halfW, fillLen, halfW * 2);
                laneG.setColor(new Color(255, 215, 110, 210));
                laneG.setStroke(new BasicStroke(2.2f));
                laneG.drawRect(0, -halfW, (int) len, halfW * 2);
            } finally {
                laneG.dispose();
            }
        } else if (b1.isLungeWindup()) {
            double progress = b1.getWindupProgress();
            int radius = 105;
            int innerR = (int) Math.round(radius * progress);
            tg.setColor(new Color(255, 145, 50, 50));
            tg.fillOval((int) (cx - innerR), (int) (cy - innerR), innerR * 2, innerR * 2);
            tg.setColor(new Color(255, 195, 75, 210));
            tg.setStroke(new BasicStroke(2.5f));
            tg.drawOval((int) (cx - radius), (int) (cy - radius), radius * 2, radius * 2);
        }
    }

    private void renderBoss2Telegraph(Graphics2D tg, Boss2 b2) {
        if (!b2.isExplosionCharging()) {
            return;
        }
        double cx = b2.getCenterX();
        double cy = b2.getCenterY();
        double radius = b2.getExplosionRadius();
        double progress = b2.getExplosionChargeProgress();
        int outerR = (int) Math.round(radius);
        int innerR = (int) Math.round(radius * progress);

        tg.setColor(new Color(107, 255, 59, 42));
        tg.fillOval((int) (cx - outerR), (int) (cy - outerR), outerR * 2, outerR * 2);
        tg.setColor(new Color(107, 255, 59, 105));
        tg.fillOval((int) (cx - innerR), (int) (cy - innerR), innerR * 2, innerR * 2);
        tg.setColor(new Color(170, 255, 110, 225));
        tg.setStroke(new BasicStroke(2.5f));
        tg.drawOval((int) (cx - outerR), (int) (cy - outerR), outerR * 2, outerR * 2);
    }

    private void renderBoss4Telegraph(Graphics2D tg, Boss4 b4, Player player) {
        if (b4.isSnatchTelegraphing()) {
            double sx = b4.getArmStartX();
            double sy = b4.getArmStartY();
            double tx = b4.getTargetX();
            double ty = b4.getTargetY();
            double progress = b4.getSnatchTelegraphProgress();
            int r = (int) Math.round(14 + 12 * progress);

            tg.setColor(new Color(220, 45, 55, 175));
            tg.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                    0f, new float[]{6f, 6f}, 0f));
            tg.drawLine((int) sx, (int) sy, (int) tx, (int) ty);
            tg.setStroke(new BasicStroke(2.5f));
            tg.setColor(new Color(255, 65, 75, 110));
            tg.fillOval((int) (sx - r), (int) (sy - r), r * 2, r * 2);
            tg.setColor(new Color(255, 120, 120, 230));
            tg.drawOval((int) (sx - r), (int) (sy - r), r * 2, r * 2);
        }

        if (b4.isGrabbingPlayer() && player != null && !player.isDead()) {
            int barW = 140;
            int barH = 10;
            int bx = (int) Math.round(player.getCenterX() - barW / 2.0);
            int by = (int) Math.round(player.getY() - 28);
            double ratio = b4.getStruggleProgress() / (double) Math.max(1, b4.getStruggleRequired());

            tg.setColor(new Color(15, 12, 16, 210));
            tg.fillRoundRect(bx - 4, by - 18, barW + 8, barH + 22, 6, 6);
            tg.setColor(new Color(255, 95, 95));
            tg.setFont(new Font("SansSerif", Font.BOLD, 11));
            tg.drawString("MASH [SPACE] / [E] (" + b4.getStruggleProgress() + "/" + b4.getStruggleRequired() + ")",
                    bx, by - 4);
            tg.setColor(new Color(60, 25, 30));
            tg.fillRect(bx, by, barW, barH);
            tg.setColor(new Color(90, 235, 145));
            tg.fillRect(bx, by, (int) Math.round(barW * ratio), barH);
            tg.setColor(new Color(230, 230, 230, 180));
            tg.drawRect(bx, by, barW, barH);
        }
    }

    private void renderScaldHoundTelegraph(Graphics2D tg, ScaldHound hound) {
        double cx = hound.getCenterX();
        double cy = hound.getCenterY();
        double r = ScaldHound.STEAM_CONE_RANGE;
        double centerDeg = -Math.toDegrees(Math.atan2(hound.getSteamDirY(), hound.getSteamDirX()));
        double halfDeg = Math.toDegrees(ScaldHound.STEAM_CONE_HALF_ANGLE_RAD);
        Arc2D.Double cone = new Arc2D.Double(cx - r, cy - r, r * 2, r * 2,
                centerDeg - halfDeg, halfDeg * 2, Arc2D.PIE);
        int alpha = (int) Math.round(50 + 85 * hound.getSteamTelegraphProgress());
        tg.setColor(new Color(255, 175, 85, alpha));
        tg.fill(cone);
        tg.setColor(new Color(255, 225, 160, 195));
        tg.setStroke(new BasicStroke(1.8f));
        tg.draw(cone);
    }

    private void renderBossHealthBar(Graphics2D g2, Room room) {
        if (room == null || room.getRoomType() != Room.RoomType.BOSS) {
            return;
        }
        Boss activeBoss = null;
        for (Enemy e : room.getEnemies()) {
            if (e instanceof Boss boss && !boss.isDead()) {
                activeBoss = boss;
                break;
            }
        }
        if (activeBoss == null) {
            return;
        }

        Graphics2D hg = (Graphics2D) g2.create();
        try {
            hg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int barW = 460;
            int barH = 18;
            int bx = (MainGame.WINDOW_WIDTH - barW) / 2;
            int by = MainGame.WINDOW_HEIGHT - 44;

            hg.setColor(new Color(10, 10, 14, 195));
            hg.fillRoundRect(bx - 10, by - 24, barW + 20, barH + 32, 8, 8);

            hg.setFont(new Font("SansSerif", Font.BOLD, 13));
            hg.setColor(new Color(242, 236, 220));
            String title = activeBoss.getName();
            if (activeBoss instanceof Boss1 b1 && b1.isEnraged()) {
                title += "  [ENRAGED]";
            }
            hg.drawString(title, bx, by - 6);

            String hpText = activeBoss.getHp() + " / " + activeBoss.getMaxHp();
            FontMetrics fm = hg.getFontMetrics();
            hg.drawString(hpText, bx + barW - fm.stringWidth(hpText), by - 6);

            hg.setColor(new Color(45, 20, 22));
            hg.fillRoundRect(bx, by, barW, barH, 6, 6);

            double ratio = Math.max(0.0, Math.min(1.0, activeBoss.getHp() / (double) Math.max(1, activeBoss.getMaxHp())));
            int fillW = (int) Math.round(barW * ratio);
            boolean enraged = (activeBoss instanceof Boss1 b1 && b1.isEnraged())
                    || (activeBoss instanceof Boss2 && ratio <= 0.60);
            hg.setColor(enraged ? new Color(232, 111, 44) : new Color(201, 56, 46));
            hg.fillRoundRect(bx, by, fillW, barH, 6, 6);

            if (activeBoss instanceof Boss2 b2) {
                int splitX = bx + (int) Math.round(barW * b2.getSplitHpThreshold());
                hg.setColor(new Color(255, 255, 255, 210));
                hg.setStroke(new BasicStroke(2f));
                hg.drawLine(splitX, by - 2, splitX, by + barH + 2);
            }

            hg.setColor(new Color(220, 205, 175, 190));
            hg.setStroke(new BasicStroke(1.6f));
            hg.drawRoundRect(bx, by, barW, barH, 6, 6);
        } finally {
            hg.dispose();
        }
    }

}



