package screens.render;

import game.GameClock;
import map.FloorTheme;
import map.Room;
import screens.AssetLoader;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Loads, tints, premultiplies, and caches themed environment sprites, animated GIF frames,
 * and procedural shadow/AO/wear sprites shared across room, entity, and floor renderers.
 */
public final class EnvironmentSpriteCache {
    private static final long ENV_GIF_FRAME_DURATION_MS = 220L;

    private final BufferedImage contactShadowImage;
    private final BufferedImage aoNorthImage;
    private final BufferedImage aoWestImage;
    private final BufferedImage aoEastImage;
    private final BufferedImage aoSouthImage;
    private final BufferedImage floorWearPatch;

    private BufferedImage baseFloorImage;
    private BufferedImage baseWallImage;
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

    private float floor1TintR = 0.76f;
    private float floor1TintG = 0.70f;
    private float floor1TintB = 0.42f;

    private final Map<String, Optional<BufferedImage>> imageCache = new HashMap<>();
    private final Map<String, BufferedImage[]> gifCache = new HashMap<>();

    public EnvironmentSpriteCache() {
        this.contactShadowImage = createContactShadowSprite();
        int ts = Room.TILE_SIZE;
        this.aoNorthImage = createGradientStrip(ts, 18, 0, 0, 0, 18, 125);
        this.aoWestImage = createGradientStrip(12, ts, 0, 0, 12, 0, 85);
        this.aoEastImage = createGradientStrip(12, ts, 12, 0, 0, 0, 85);
        this.aoSouthImage = createGradientStrip(ts, 8, 0, 8, 0, 0, 60);
        this.floorWearPatch = createFloorWearPatch(48);
    }

    public void loadTheme(FloorTheme theme) {
        String path = theme.getAssetsPath();
        BufferedImage rawBaseFloor = AssetLoader.loadImage(path + "tile_floor_backrooms.png");
        if (theme == FloorTheme.LEVEL_0_LOBBY && rawBaseFloor != null) {
            calibrateFloor1PaletteTint(rawBaseFloor);
        }
        baseFloorImage = AssetLoader.toPremultiplied(rawBaseFloor);
        baseWallImage = AssetLoader.toPremultiplied(AssetLoader.loadImage(path + "wall_baseboard.png"));
        wallTopRimImage = AssetLoader.toPremultiplied(AssetLoader.loadImage(path + "wall_top_rim.png"));
        wallBotRimImage = (theme == FloorTheme.LEVEL_2_PIPEDREAM)
                ? baseWallImage
                : AssetLoader.toPremultiplied(AssetLoader.loadImage(path + "wall_bottom_rim.png"));

        wallBorderBottomImage = AssetLoader.toPremultiplied(AssetLoader.loadImage(path + "wall_border.png"));
        wallBorderLeftImage = rotate90Clockwise(wallBorderBottomImage);
        wallBorderTopImage = rotate90Clockwise(wallBorderLeftImage);
        wallBorderRightImage = rotate90Clockwise(wallBorderTopImage);

        wallCornerBottomLeftImage = AssetLoader.toPremultiplied(AssetLoader.loadImage(path + "wall_corner.png"));
        wallCornerTopLeftImage = rotate90Clockwise(wallCornerBottomLeftImage);
        wallCornerTopRightImage = rotate90Clockwise(wallCornerTopLeftImage);
        wallCornerBottomRightImage = rotate90Clockwise(wallCornerTopRightImage);

        portalSpritePath = switch (theme) {
            case LEVEL_0_LOBBY -> "/floor1/tiles_addon/tile_portal_noclip.gif";
            case LEVEL_2_PIPEDREAM, LEVEL_3_OFFICE -> path + "wall_doorway_opened.png";
        };
        doorClosedImage = AssetLoader.toPremultiplied(AssetLoader.loadImage(path + "wall_doorway_closed.png"));
    }

    public BufferedImage getImage(String path) {
        if (path == null) {
            return null;
        }
        if (path.toLowerCase(Locale.ROOT).endsWith(".gif")) {
            BufferedImage[] frames = gifCache.computeIfAbsent(path, this::loadGifFrames);
            if (frames != null && frames.length > 0) {
                int idx = (int) ((GameClock.millis() / ENV_GIF_FRAME_DURATION_MS) % frames.length);
                return frames[idx];
            }
            return null;
        }
        return imageCache.computeIfAbsent(path, p -> {
            if (p.endsWith("#looted")) {
                String basePath = p.substring(0, p.length() - "#looted".length());
                BufferedImage base = AssetLoader.loadImage(basePath);
                return Optional.ofNullable(base == null ? null : AssetLoader.toPremultiplied(createLootedVariant(base)));
            }
            BufferedImage raw = AssetLoader.loadImage(p);
            if (raw == null) {
                return Optional.empty();
            }
            if (needsFloor1FloorTint(p)) {
                raw = applyRgbTint(raw, floor1TintR, floor1TintG, floor1TintB);
            } else if (p.startsWith("/floor1/tiles_addon/wall_wallpaper_")) {
                raw = harmonizeFloor1WallTile(raw);
            }
            return Optional.of(AssetLoader.toPremultiplied(raw));
        }).orElse(null);
    }

    public void drawContactShadow(Graphics2D g2, int centerX, int footY, int width, int height) {
        g2.drawImage(contactShadowImage, centerX - width / 2, footY - height / 2, width, height, null);
    }

    public BufferedImage getBaseFloorImage() { return baseFloorImage; }
    public BufferedImage getBaseWallImage() { return baseWallImage; }
    public BufferedImage getWallTopRimImage() { return wallTopRimImage; }
    public BufferedImage getWallBotRimImage() { return wallBotRimImage; }
    public String getPortalSpritePath() { return portalSpritePath; }
    public BufferedImage getDoorClosedImage() { return doorClosedImage; }
    public BufferedImage getWallBorderBottomImage() { return wallBorderBottomImage; }
    public BufferedImage getWallBorderLeftImage() { return wallBorderLeftImage; }
    public BufferedImage getWallBorderRightImage() { return wallBorderRightImage; }
    public BufferedImage getWallBorderTopImage() { return wallBorderTopImage; }
    public BufferedImage getWallCornerBottomLeftImage() { return wallCornerBottomLeftImage; }
    public BufferedImage getWallCornerBottomRightImage() { return wallCornerBottomRightImage; }
    public BufferedImage getWallCornerTopLeftImage() { return wallCornerTopLeftImage; }
    public BufferedImage getWallCornerTopRightImage() { return wallCornerTopRightImage; }
    public BufferedImage getAoNorthImage() { return aoNorthImage; }
    public BufferedImage getAoWestImage() { return aoWestImage; }
    public BufferedImage getAoEastImage() { return aoEastImage; }
    public BufferedImage getAoSouthImage() { return aoSouthImage; }
    public BufferedImage getFloorWearPatch() { return floorWearPatch; }

    private static BufferedImage createContactShadowSprite() {
        BufferedImage shadow = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D sg = shadow.createGraphics();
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
        return shadow;
    }

    private static BufferedImage createGradientStrip(int w, int h, int x1, int y1, int x2, int y2, int maxAlpha) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = img.createGraphics();
        g.setPaint(new GradientPaint(x1, y1, new Color(0, 0, 0, maxAlpha), x2, y2, new Color(0, 0, 0, 0)));
        g.fillRect(0, 0, w, h);
        g.dispose();
        return img;
    }

    /** Pre-bakes a soft organic carpet wear smudge to break up repeating floor tiles. */
    private static BufferedImage createFloorWearPatch(int size) {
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

    private static boolean needsFloor1FloorTint(String path) {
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

    private static BufferedImage createLootedVariant(BufferedImage src) {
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
                int lum = Math.round(0.299f * r + 0.587f * g + 0.114f * b);
                int dr = Math.round((r * 0.45f + lum * 0.55f) * 0.54f);
                int dg = Math.round((g * 0.45f + lum * 0.55f) * 0.54f);
                int db = Math.round((b * 0.45f + lum * 0.55f) * 0.58f);
                out.setRGB(x, y, (a << 24) | (dr << 16) | (dg << 8) | db);
            }
        }
        return out;
    }

    private static BufferedImage applyRgbTint(BufferedImage src, float rm, float gm, float bm) {
        int w = src.getWidth();
        int h = src.getHeight();
        BufferedImage tinted = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = src.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                if (a == 0) continue;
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
        try {
            BufferedImage[] rawFrames = AssetLoader.loadGifFrames(path);
            for (int i = 0; i < rawFrames.length; i++) {
                BufferedImage frame = rawFrames[i];
                if (path.contains("tile_portal_noclip")) {
                    frame = harmonizeNoclipPortalFrame(frame, floor1TintR, floor1TintG, floor1TintB);
                }
                rawFrames[i] = AssetLoader.toPremultiplied(frame);
            }
            return rawFrames;
        } catch (IOException e) {
            System.err.println("Cannot load GIF asset " + path + ": " + e.getMessage());
            BufferedImage fallback = AssetLoader.loadImage(path);
            return fallback != null ? new BufferedImage[]{AssetLoader.toPremultiplied(fallback)} : new BufferedImage[0];
        }
    }
}
