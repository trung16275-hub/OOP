package screens.render;

import game.MainGame;
import map.FloorTheme;
import map.Room;
import map.WorldMap;
import model.combatant.Projectile;
import model.combatant.RoomEffect;
import model.combatant.player.Player;
import model.floor.FloorMechanic;
import model.note.EnemyNote;
import model.weapon.Weapon;
import screens.assets.AssetLoader;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Coordinates the order in which the game world and HUD are drawn. */
public final class GameRenderer {
    private static final int VHS_GRAIN_FRAME_COUNT = 4;
    private static final double ROOM_TRANSITION_DURATION_SEC = 0.40;
    private static final double VHS_FRAME_DURATION_SEC = 0.055;

    private final RoomRenderer roomRenderer = new RoomRenderer();
    private final CombatEffectRenderer combatEffects = new CombatEffectRenderer();
    private final EntityRenderer entityRenderer = new EntityRenderer(roomRenderer, combatEffects);
    private final FloorEffectRenderer floorEffects = new FloorEffectRenderer(roomRenderer);
    private final HudRenderer hudRenderer = new HudRenderer(roomRenderer);
    private final DebugRenderer debugRenderer = new DebugRenderer();
    private final BufferedImage[] vhsGrainFrames = loadVhsGrainFrames();

    private double roomTransitionElapsedSec;
    private double roomTransitionRemainingSec;

    /** State read by the renderer while GamePanel holds its state lock. */
    public record Frame(Player player, Room room, WorldMap worldMap, List<Projectile> projectiles,
                        List<Projectile> enemyProjectiles, List<RoomEffect> roomEffects, long playerDeathElapsedMs,
                        Weapon[] inventorySlots, int waterCount, EnemyNote openNote, boolean muted) {}

    public void render(Graphics2D g2, Frame frame) {
        FloorMechanic mechanic = frame.worldMap().getMechanic();
        if (!floorEffects.renderJumpscare(g2, mechanic)) {
            floorEffects.renderWithScreenEffects(g2, mechanic, scene -> renderWorld(scene, frame));
            hudRenderer.render(g2, frame.player(), frame.room(), frame.worldMap(), mechanic);
            renderRoomTransitionVfx(g2);
        }

        if (!mechanic.isHandlingDeath()) {
            if (!frame.player().isDead()) {
                hudRenderer.renderInventory(g2, frame.player(), frame.inventorySlots(), frame.waterCount());
            }
            if (frame.openNote() != null) {
                hudRenderer.renderEnemyNote(g2, frame.openNote());
            }
            if (frame.muted()) {
                hudRenderer.renderMutedBadge(g2);
            }
        }
    }

    private void renderWorld(Graphics2D g2, Frame frame) {
        Room room = frame.room();
        Player player = frame.player();
        int camX = cameraOffset(room.getWidth() * Room.TILE_SIZE, MainGame.WINDOW_WIDTH, player.getX());
        int camY = cameraOffset(room.getHeight() * Room.TILE_SIZE, MainGame.WINDOW_HEIGHT, player.getY());

        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
        g2.translate(-camX, -camY);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        roomRenderer.renderRoom(g2, room, camX, camY);
        roomRenderer.renderDecals(g2, room.getFloorDecals(), camX, camY);
        combatEffects.renderRoomEffects(g2, frame.roomEffects());
        roomRenderer.renderPickups(g2, room);
        roomRenderer.renderWallAmbientOcclusion(g2, room, camX, camY);
        entityRenderer.renderEntitiesAndPropsYSorted(g2, room, player, frame.playerDeathElapsedMs());
        entityRenderer.renderProjectiles(g2, frame.projectiles());
        entityRenderer.renderEnemyProjectiles(g2, frame.enemyProjectiles());
        roomRenderer.renderForegroundLowerWalls(g2, room, camX, camY);
        floorEffects.renderSteamHazards(g2, room);

        var lighting = floorEffects.getRoomLighting(frame.worldMap(), room);
        if (lighting.isDullerBlackout()) {
            combatEffects.renderCombatTelegraphs(g2, room);
        }

        // The light mask is drawn in screen coordinates.
        g2.translate(camX, camY);
        floorEffects.renderLighting(g2, lighting, room, player, camX, camY);
        g2.translate(-camX, -camY);

        floorEffects.renderDarknessOverlays(g2, lighting, room, player, camX, camY);
        if (!lighting.isDullerBlackout()) {
            combatEffects.renderCombatTelegraphs(g2, room);
        }
        combatEffects.renderDullerStruggle(g2, room, player);
        floorEffects.renderExitRoomOverlays(g2, frame.worldMap(), room);
        if (!lighting.isFloor1Blackout() && !lighting.isDullerBlackout()) {
            debugRenderer.render(g2, room, player, camX, camY);
        }
        g2.translate(camX, camY);
    }

    private static int cameraOffset(int roomSize, int screenSize, double playerPosition) {
        if (roomSize <= screenSize) {
            return -(screenSize - roomSize) / 2;
        }
        return (int) Math.max(0, Math.min(playerPosition - screenSize / 2, roomSize - screenSize));
    }

    public void loadTheme(FloorTheme theme) {
        roomRenderer.loadTheme(theme);
        floorEffects.loadTheme(theme);
    }

    public void updateLighting(Room room, Player player, double deltaSeconds) {
        floorEffects.updateLighting(room, player, deltaSeconds);
    }

    public int getPlayerDeathDurationMs(Player player) {
        return entityRenderer.getPlayerDeathDurationMs(player);
    }

    public void triggerRoomTransitionVfx() {
        roomTransitionElapsedSec = 0.0;
        roomTransitionRemainingSec = ROOM_TRANSITION_DURATION_SEC;
    }

    public void clearRoomTransitionVfx() {
        roomTransitionElapsedSec = 0.0;
        roomTransitionRemainingSec = 0.0;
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

}
