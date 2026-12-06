package screens.render;

import game.MainGame;
import map.Direction;
import map.FloorTheme;
import map.Room;
import map.RoomDecal;
import map.TileType;
import model.pickup.ContainerPickup;
import model.pickup.Pickup;
import model.prop.RoomProp;
import screens.assets.AssetLoader;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Draws room tiles, decorations, and shadows using the active floor's textures. */
final class RoomRenderer {
    private static final long ENV_GIF_FRAME_DURATION_MS = 220L;
    private static final Color FLOOR_COLOR = new Color(82, 82, 82);
    private static final Color DOOR_CLOSED_COLOR = new Color(139, 128, 0);

    private BufferedImage contactShadowImage;
    private BufferedImage aoNorthImage;
    private BufferedImage aoWestImage;
    private BufferedImage aoEastImage;
    private BufferedImage aoSouthImage;

    private BufferedImage baseFloorImage;
    private BufferedImage baseWallImage;
    private BufferedImage wallTopRimImage;
    private BufferedImage wallBottomRimImage;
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
    private final BufferedImage floorWearPatch;
    private float floor1TintR = 0.76f;
    private float floor1TintG = 0.70f;
    private float floor1TintB = 0.42f;

    private final Map<String, BufferedImage> imageCache = new HashMap<>();
    private final Map<String, BufferedImage[]> gifCache = new HashMap<>();

    RoomRenderer() {
        initShadowSprites();
        floorWearPatch = createFloorWearPatch(48);
    }

    void loadTheme(FloorTheme theme) {
        String path = theme.getAssetsPath();
        BufferedImage rawBaseFloor = AssetLoader.loadImage(path + "tile_floor_backrooms.png");
        if (theme == FloorTheme.LEVEL_0_LOBBY && rawBaseFloor != null) {
            calibrateFloor1PaletteTint(rawBaseFloor);
        }
        baseFloorImage = toPremultiplied(rawBaseFloor);
        baseWallImage = toPremultiplied(AssetLoader.loadImage(path + "wall_baseboard.png"));
        wallTopRimImage = toPremultiplied(AssetLoader.loadImage(path + "wall_top_rim.png"));
        wallBottomRimImage = (theme == FloorTheme.LEVEL_2_PIPEDREAM)
                ? baseWallImage
                : toPremultiplied(AssetLoader.loadImage(path + "wall_bottom_rim.png"));

        wallBorderBottomImage = toPremultiplied(AssetLoader.loadImage(path + "wall_border.png"));
        wallBorderLeftImage = rotate90Clockwise(wallBorderBottomImage);
        wallBorderTopImage = rotate90Clockwise(wallBorderLeftImage);
        wallBorderRightImage = rotate90Clockwise(wallBorderTopImage);

        wallCornerBottomLeftImage = toPremultiplied(AssetLoader.loadImage(path + "wall_corner.png"));
        wallCornerTopLeftImage = rotate90Clockwise(wallCornerBottomLeftImage);
        wallCornerTopRightImage = rotate90Clockwise(wallCornerTopLeftImage);
        wallCornerBottomRightImage = rotate90Clockwise(wallCornerTopRightImage);

        portalSpritePath = switch (theme) {
            case LEVEL_0_LOBBY -> "/floors/floor1/tiles_addon/tile_portal_noclip.gif";
            case LEVEL_2_PIPEDREAM -> path + "wall_doorway_opened.png";
            case LEVEL_3_OFFICE -> path + "wall_doorway_opened.png";
        };
        doorClosedImage = toPremultiplied(AssetLoader.loadImage(path + "wall_doorway_closed.png"));
    }

    void renderRoom(Graphics2D g2, Room room, int camX, int camY) {
        int tileSize = Room.TILE_SIZE;
        BufferedImage portalImg = getCachedImage(portalSpritePath);
        int minTileX = Math.max(0, camX / tileSize);
        int maxTileX = Math.min(room.getWidth() - 1, (camX + MainGame.WINDOW_WIDTH - 1) / tileSize);
        int minTileY = Math.max(0, camY / tileSize);
        int maxTileY = Math.min(room.getHeight() - 1, (camY + MainGame.WINDOW_HEIGHT - 1) / tileSize);

        for (int x = minTileX; x <= maxTileX; x++) {
            for (int y = minTileY; y <= maxTileY; y++) {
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
                        } else if (baseFloorImage != null) {
                            g2.drawImage(baseFloorImage, px, py, tileSize, tileSize, null);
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
        renderDecals(g2, room.getWallDecals(), camX, camY);

        // The portal spans the four center tiles set by Room.spawnPortal().
        int centerX = room.getWidth() / 2;
        int centerY = room.getHeight() / 2;
        if (portalImg != null && room.getTile(centerX, centerY) == TileType.PORTAL) {
            g2.drawImage(portalImg, (centerX - 1) * tileSize, (centerY - 1) * tileSize,
                    2 * tileSize, 2 * tileSize, null);
        }
    }

    void renderDecals(Graphics2D g2, List<RoomDecal> decals, int camX, int camY) {
        if (decals == null || decals.isEmpty()) {
            return;
        }
        Composite oldComp = g2.getComposite();
        for (RoomDecal decal : decals) {
            int pad = Math.max(decal.width(), decal.height());
            if (decal.x() + pad < camX || decal.x() - pad > camX + MainGame.WINDOW_WIDTH
                    || decal.y() + pad < camY || decal.y() - pad > camY + MainGame.WINDOW_HEIGHT) {
                continue;
            }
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

    void renderWallAmbientOcclusion(Graphics2D g2, Room room, int camX, int camY) {
        int ts = Room.TILE_SIZE;
        int minTileX = Math.max(0, camX / ts);
        int maxTileX = Math.min(room.getWidth() - 1, (camX + MainGame.WINDOW_WIDTH - 1) / ts);
        int minTileY = Math.max(0, camY / ts);
        int maxTileY = Math.min(room.getHeight() - 1, (camY + MainGame.WINDOW_HEIGHT - 1) / ts);

        for (int x = minTileX; x <= maxTileX; x++) {
            for (int y = minTileY; y <= maxTileY; y++) {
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

    void renderForegroundLowerWalls(Graphics2D g2, Room room, int camX, int camY) {
        int tileSize = Room.TILE_SIZE;
        int minTileX = Math.max(0, camX / tileSize);
        int maxTileX = Math.min(room.getWidth() - 1, (camX + MainGame.WINDOW_WIDTH - 1) / tileSize);
        int minTileY = Math.max(0, camY / tileSize);
        int maxTileY = Math.min(room.getHeight() - 1, (camY + MainGame.WINDOW_HEIGHT - 1) / tileSize);

        for (int x = minTileX; x <= maxTileX; x++) {
            for (int y = minTileY; y <= maxTileY; y++) {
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

    void renderProp(Graphics2D g2, RoomProp prop) {
        BufferedImage sprite = getCachedImage(prop.spriteKey());
        int shadowW = Math.round(prop.width() * 0.9f);
        int shadowH = Math.max(8, Math.round(shadowW * 0.30f));
        renderContactShadow(g2, prop.x() + prop.width() / 2, prop.y() + prop.height() - 2, shadowW, shadowH);
        if (sprite != null) {
            g2.drawImage(sprite, prop.x(), prop.y(), prop.width(), prop.height(), null);
        } else {
            g2.setColor(new Color(95, 80, 65));
            g2.fillRect(prop.x(), prop.y(), prop.width(), prop.height());
        }
    }

    void renderPickups(Graphics2D g2, Room room) {
        for (Pickup pickup : room.getPickups()) {
            if (!(pickup instanceof ContainerPickup)) {
                renderPickupSprite(g2, pickup.prop());
            }
        }
    }

    private void renderPickupSprite(Graphics2D g2, RoomProp prop) {
        BufferedImage sprite = getCachedImage(prop.spriteKey());
        if (sprite != null) {
            g2.drawImage(sprite, prop.x(), prop.y(), prop.width(), prop.height(), null);
        }
    }

    void renderContactShadow(Graphics2D g2, int centerX, int footY, int width, int height) {
        g2.drawImage(contactShadowImage, centerX - width / 2, footY - height / 2, width, height, null);
    }

    BufferedImage getCachedImage(String path) {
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
        return imageCache.computeIfAbsent(path, p -> {
            BufferedImage raw = AssetLoader.loadImage(p);
            if (raw == null) {
                return null;
            }
            if (needsFloor1FloorTint(p)) {
                raw = applyRgbTint(raw, floor1TintR, floor1TintG, floor1TintB);
            } else if (p.startsWith("/floors/floor1/tiles_addon/wall_wallpaper_")) {
                raw = harmonizeFloor1WallTile(raw);
            }
            return toPremultiplied(raw);
        });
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
                    case 2 -> img = baseWallImage;
                    case 3 -> img = wallBottomRimImage;
                }
            }
        }
        // Extended West/East Hallway Wallpaper Rims (all the way to x = 0 and x = w - 1)
        else if (((x <= padX + 1) || (x >= w - padX - 2))
                && (y == doorY - 3 || y == doorY - 2)
                && isWalkable(room, x, doorY)) {
            if (y == doorY - 3) img = wallTopRimImage;
            else if (y == doorY - 2) img = wallBottomRimImage;
        }
        // 2. Interior 2.5D Structural Pillars & Partitions (south-facing wallpaper facade)
        else if (x >= padX + 2 && x <= w - padX - 3 && y >= padY + 4 && y <= h - padY - 3
                && openSouth && !openNorth) {
            img = wallOverride != null ? getCachedImage(wallOverride) : wallBottomRimImage;
            interiorFacade = true;
        } else if (x >= padX + 2 && x <= w - padX - 3 && y >= padY + 4 && y <= h - padY - 3
                && !openSouth && !openNorth && isWalkable(room, x, y + 2)) {
            img = wallOverride != null ? getCachedImage(wallOverride) : baseWallImage;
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

    private void initShadowSprites() {
        // 1. Soft oval contact shadow (for entities and bullet)
        contactShadowImage = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB_PRE);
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
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = img.createGraphics();
        g.setPaint(new GradientPaint(x1, y1, new Color(0, 0, 0, maxAlpha), x2, y2, new Color(0, 0, 0, 0)));
        g.fillRect(0, 0, w, h);
        g.dispose();
        return img;
    }

    private BufferedImage createFloorWearPatch(int size) {
        BufferedImage patch = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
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

    private static BufferedImage toPremultiplied(BufferedImage src) {
        if (src == null || src.getType() == BufferedImage.TYPE_INT_ARGB_PRE) {
            return src;
        }
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    private static BufferedImage rotate90Clockwise(BufferedImage src) {
        if (src == null) {
            return null;
        }
        int width = src.getWidth();
        int height = src.getHeight();
        int type = (src.getType() == 0) ? BufferedImage.TYPE_INT_ARGB_PRE : src.getType();
        BufferedImage dest = new BufferedImage(height, width, type);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                dest.setRGB(height - 1 - y, x, src.getRGB(x, y));
            }
        }
        return dest;
    }

    private boolean needsFloor1FloorTint(String path) {
        if (!path.startsWith("/floors/floor1/")) {
            return false;
        }
        if (path.startsWith("/floors/floor1/tiles/tile_floor_") && !path.endsWith("tile_floor_backrooms.png")) {
            return true;
        }
        return path.startsWith("/floors/floor1/tiles_addon/tile_floor_")
                && !path.contains("damp_carpet")
                && !path.contains("stain_mold");
    }

    private void calibrateFloor1PaletteTint(BufferedImage backroomsTile) {
        BufferedImage cleanTile = AssetLoader.loadImage("/floors/floor1/tiles/tile_floor_clean.png");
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
        InputStream resource = RoomRenderer.class.getResourceAsStream(resourcePath);
        if (resource != null) {
            return resource;
        }
        File file = new File("assets", resourcePath.startsWith("/") ? resourcePath.substring(1) : resourcePath);
        return file.isFile() ? new FileInputStream(file) : null;
    }
}
