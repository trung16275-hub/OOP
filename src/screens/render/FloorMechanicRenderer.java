package screens.render;

import game.MainGame;
import map.Direction;
import map.Room;
import map.WorldMap;
import model.floor.FloorMechanic;
import model.floor.darkness.DarknessController;
import model.floor.darkness.DarknessState;
import model.floor.darkness.SafeZone;
import model.floor.experiment.ExperimentController;
import model.floor.pipedream.PipeDreamMechanic;
import model.floor.pipedream.SteamHazard;
import model.floor.pipedream.SteamState;
import model.player.Player;
import model.prop.RoomProp;
import screens.effects.SmilerRenderer;
import screens.effects.SteamScreenEffect;
import screens.lighting.LightSystem;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/**
 * View-side counterpart to {@link FloorMechanic}, handling Floor 1 darkness lighting/Smilers/jumpscare,
 * Floor 2 steam vents and post-process screen blur, and Floor 3 exit terminal/sign overlays.
 */
public final class FloorMechanicRenderer {
    private final EnvironmentSpriteCache sprites;
    private final LightSystem lightSystem;
    private final SmilerRenderer smilerRenderer = new SmilerRenderer();
    private SteamScreenEffect steamScreenEffect;

    public FloorMechanicRenderer(EnvironmentSpriteCache sprites, LightSystem lightSystem) {
        this.sprites = sprites;
        this.lightSystem = lightSystem;
    }

    public boolean renderJumpscareIfActive(Graphics2D g2, FloorMechanic mechanic) {
        if (mechanic instanceof DarknessController darkness && darkness.isJumpscare()) {
            renderDarknessJumpscare(g2, darkness.getJumpscareProgress());
            return true;
        }
        return false;
    }

    public void renderDarknessJumpscare(Graphics2D g2, float progress) {
        smilerRenderer.renderJumpscare(g2, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, progress);
    }

    public void renderWithScreenEffects(Graphics2D g2, FloorMechanic mechanic, Consumer<Graphics2D> worldPass) {
        float steamBlurStrength = mechanic instanceof PipeDreamMechanic pipeDream
                ? pipeDream.getSteamBlurStrength()
                : 0f;
        if (steamBlurStrength > 0f) {
            if (steamScreenEffect == null) {
                steamScreenEffect = new SteamScreenEffect();
            }
            steamScreenEffect.render(g2, steamBlurStrength, worldPass);
        } else {
            worldPass.accept(g2);
        }
    }

    public void renderSteamHazards(Graphics2D g2, Room room) {
        if (room.getSteamHazards().isEmpty()) return;
        BufferedImage vent = sprites.getImage("/floor2/tiles/tile_steam_vent_idle.png");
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

    /** Returns the Floor 3 Duller boss-room ambient override, or null when inactive. */
    public Color getDullerAmbient(WorldMap worldMap, Room room) {
        if (worldMap != null && worldMap.getMechanic() instanceof ExperimentController experiment) {
            return experiment.getBossRoomAmbient(room);
        }
        return null;
    }

    /** Renders the screen-space lightmap and returns whether a Floor 1 blackout is active in this room. */
    public boolean renderLighting(Graphics2D g2, WorldMap worldMap, Room room, Player player, int camX, int camY) {
        Color dullerAmbient = getDullerAmbient(worldMap, room);
        DarknessController darkness = getActiveDarkness(worldMap, room);
        boolean blackout = darkness != null && darkness.getState() == DarknessState.DARKNESS;
        if (dullerAmbient != null) {
            lightSystem.renderWithAmbient(g2, player, room, camX, camY, dullerAmbient);
            return blackout;
        }
        float power = darkness != null ? darkness.getRoomPower() : 1f;
        SafeZone zone = darkness != null ? darkness.getSafeZone(room) : null;
        lightSystem.render(g2, player, room, camX, camY, power, zone, blackout);
        return blackout;
    }

    /** Renders world-space Floor 1 Smiler apparitions and blocked-door warnings above lighting. */
    public void renderDarknessOverlays(Graphics2D g2, WorldMap worldMap, Room room, Player player,
                                       int camX, int camY, boolean blackout) {
        DarknessController darkness = getActiveDarkness(worldMap, room);
        if (darkness == null) return;
        if (blackout) {
            for (Point point : darkness.getSmilers(room)) {
                renderApparition(g2, room, player, point, 0.88f);
            }
        }
        if (darkness.showDoorWarning() && player != null) {
            renderDoorWarning(g2, player, camX, camY);
        }
    }

    /** Renders world-space Floor 3 exit terminal screen readout and glowing EXIT sign. */
    public void renderExperimentOverlays(Graphics2D g2, WorldMap worldMap, Room room) {
        if (worldMap != null && worldMap.getMechanic() instanceof ExperimentController experiment
                && room == experiment.getExitRoom()) {
            renderExitTerminal(g2, experiment);
            renderExitSign(g2, worldMap, room);
        }
    }

    private static DarknessController getActiveDarkness(WorldMap worldMap, Room room) {
        if (worldMap != null && worldMap.getMechanic() instanceof DarknessController darkness
                && darkness.isActive() && darkness.applies(worldMap.getFloorLevel(), room)) {
            return darkness;
        }
        return null;
    }

    private static void renderSteamVent(Graphics2D g2, BufferedImage sprite, SteamHazard hazard, double angle) {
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

    private static void renderDoorWarning(Graphics2D g, Player player, int camX, int camY) {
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

    private void renderApparition(Graphics2D g, Room room, Player player, Point point, float opacity) {
        if (point == null || player == null || opacity <= 0f) return;
        Rectangle feet = player.getMovementBounds();
        double x = feet.getCenterX();
        double y = feet.getCenterY();
        int steps = Math.max(1, (int) Math.ceil(point.distance(x, y) / 3));
        for (int step = 1; step <= steps; step++) {
            int sampleX = (int) (x + (point.x - x) * step / steps);
            int sampleY = (int) (y + (point.y - y) * step / steps);
            if (room.checkCollision(new Rectangle(sampleX, sampleY, 1, 1))) return;
        }
        smilerRenderer.render(g, point.x, point.y, 0.63, opacity);
    }

    private static void renderExitTerminal(Graphics2D g2, ExperimentController experiment) {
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
        BufferedImage sign = sprites.getImage("/floor3/props_addon/prop_exit_sign_green.png");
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
}
