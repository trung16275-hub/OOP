package screens;

import game.MainGame;
import map.FloorTheme;
import map.Room;
import map.WorldMap;
import model.Projectile;
import model.RoomEffect;
import model.floor.FloorMechanic;
import model.note.EnemyNote;
import model.player.Player;
import model.weapon.Weapon;
import screens.effects.RoomTransitionVfx;
import screens.lighting.LightSystem;
import screens.render.CombatDebugRenderer;
import screens.render.CombatTelegraphRenderer;
import screens.render.EntityRenderer;
import screens.render.EnvironmentSpriteCache;
import screens.render.FloorMechanicRenderer;
import screens.render.HudRenderer;
import screens.render.RoomRenderer;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Collections;
import java.util.List;

/**
 * Top-level frame orchestrator that manages camera translation and render-pass ordering
 * across the room, entity, floor-mechanic, telegraph, HUD, debug, and transition renderers.
 */
public class GameRenderer {
    private final EnvironmentSpriteCache spriteCache = new EnvironmentSpriteCache();
    private final LightSystem lightSystem = new LightSystem();
    private final RoomRenderer roomRenderer = new RoomRenderer(spriteCache);
    private final EntityRenderer entityRenderer = new EntityRenderer(spriteCache, AnimationCatalog.getInstance());
    private final CombatTelegraphRenderer telegraphRenderer = new CombatTelegraphRenderer();
    private final FloorMechanicRenderer floorMechanicRenderer = new FloorMechanicRenderer(spriteCache, lightSystem);
    private final HudRenderer hudRenderer = new HudRenderer(spriteCache);
    private final CombatDebugRenderer debugRenderer = new CombatDebugRenderer();
    private final RoomTransitionVfx roomTransitionVfx = new RoomTransitionVfx();

    public GameRenderer() {
    }

    public void render(Graphics2D g2, Player player, Room room) {
        render(g2, player, room, null);
    }

    public void render(Graphics2D g2, Player player, Room room, WorldMap worldMap) {
        render(g2, player, room, worldMap, Collections.emptyList());
    }

    public void render(Graphics2D g2, Player player, Room room, WorldMap worldMap,
                       List<Projectile> projectiles) {
        render(g2, player, room, worldMap, projectiles, 0);
    }

    void render(Graphics2D g2, Player player, Room room, WorldMap worldMap,
                List<Projectile> projectiles, long playerDeathElapsedMs) {
        render(g2, player, room, worldMap, projectiles, playerDeathElapsedMs, List.of(), List.of());
    }

    void render(Graphics2D g2, Player player, Room room, WorldMap worldMap,
                List<Projectile> projectiles, long playerDeathElapsedMs,
                List<Projectile> enemyProjectiles, List<RoomEffect> roomEffects) {
        FloorMechanic mechanic = worldMap == null ? FloorMechanic.NONE : worldMap.getMechanic();
        if (floorMechanicRenderer.renderJumpscareIfActive(g2, mechanic)) {
            return;
        }

        floorMechanicRenderer.renderWithScreenEffects(g2, mechanic, scene -> renderWorld(
                scene, player, room, worldMap, projectiles, playerDeathElapsedMs, enemyProjectiles, roomEffects));

        hudRenderer.renderHud(g2, player, room, worldMap, mechanic);
        roomTransitionVfx.render(g2);
    }

    void renderInventory(Graphics2D g2, Player player, List<Weapon> weapons) {
        hudRenderer.renderInventory(g2, player, weapons);
    }

    private void renderWorld(Graphics2D g2, Player player, Room room, WorldMap worldMap,
                             List<Projectile> projectiles, long playerDeathElapsedMs,
                             List<Projectile> enemyProjectiles, List<RoomEffect> roomEffects) {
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

        // 2. World pass before lighting
        g2.translate(-camX, -camY);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        roomRenderer.renderRoom(g2, room, camX, camY);
        roomRenderer.renderDecals(g2, room.getFloorDecals(), camX, camY);
        entityRenderer.renderRoomEffects(g2, roomEffects);
        entityRenderer.renderGroundPickups(g2, room);
        roomRenderer.renderWallAmbientOcclusion(g2, room, camX, camY);
        entityRenderer.renderEntitiesAndPropsYSorted(g2, room, player, playerDeathElapsedMs);
        entityRenderer.renderProjectiles(g2, projectiles);
        entityRenderer.renderEnemyProjectiles(g2, enemyProjectiles);
        roomRenderer.renderForegroundLowerWalls(g2, room, camX, camY);
        floorMechanicRenderer.renderSteamHazards(g2, room);
        Color dullerAmbient = floorMechanicRenderer.getDullerAmbient(worldMap, room);
        boolean dullerBlackout = Color.BLACK.equals(dullerAmbient);
        if (dullerBlackout) {
            telegraphRenderer.render(g2, room, player);
        }
        g2.translate(camX, camY);

        // 3. Screen-space lighting & blackout pass
        boolean blackout = floorMechanicRenderer.renderLighting(g2, worldMap, room, player, camX, camY);

        // 4. World-space overlays rendered above lighting (Smilers, telegraphs, exit terminal, debug)
        g2.translate(-camX, -camY);
        floorMechanicRenderer.renderDarknessOverlays(g2, worldMap, room, player, camX, camY, blackout);
        if (!dullerBlackout) {
            telegraphRenderer.render(g2, room, player);
        }
        telegraphRenderer.renderDullerStruggle(g2, room, player);
        floorMechanicRenderer.renderExperimentOverlays(g2, worldMap, room);
        debugRenderer.render(g2, room, player, camX, camY, blackout || dullerBlackout);
        g2.translate(camX, camY);
    }

    public void loadTheme(FloorTheme theme) {
        spriteCache.loadTheme(theme);
        lightSystem.setTheme(theme);
    }

    void renderEnemyNote(Graphics2D g2, EnemyNote note) {
        hudRenderer.renderEnemyNote(g2, note);
    }

    int getPlayerDeathDurationMs(Player player) {
        return entityRenderer.getPlayerDeathDurationMs(player);
    }

    public void renderDarknessJumpscare(Graphics2D g, float progress) {
        floorMechanicRenderer.renderDarknessJumpscare(g, progress);
    }

    public LightSystem getLightSystem() {
        return lightSystem;
    }

    public void triggerRoomTransitionVfx() {
        roomTransitionVfx.trigger();
    }

    public void clearRoomTransitionVfx() {
        roomTransitionVfx.clear();
    }

    public boolean isRoomTransitionVfxActive() {
        return roomTransitionVfx.isActive();
    }

    public void updateVfx(double deltaSeconds) {
        roomTransitionVfx.update(deltaSeconds);
    }
}
