package screens.lighting;

import game.MainGame;
import map.FloorTheme;
import map.Room;
import model.player.Player;
import model.puzzle.PasswordPuzzle;
import model.puzzle.SafeZone;
import screens.AssetLoader;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

public class LightSystem {
    private static final float PLAYER_HALO_RADIUS = 60f;
    private static final double FLASHLIGHT_TURN_SPEED = 14.0;
    private static final int FLASHLIGHT_MASK_W = 400;
    private static final int FLASHLIGHT_MASK_H = 340;
    private static final double FLASHLIGHT_ORIGIN_X = 18.0;

    private final BufferedImage lightMap;
    private final BufferedImage puzzleLampOn;
    private final BufferedImage puzzleLampOff;
    private BufferedImage lampFixtureImage;
    private final BufferedImage bulkheadAmberImage;
    private final BufferedImage bulkheadRedImage;
    private final BufferedImage tubeLightMaskWarm;
    private final BufferedImage tubeLightMaskAmber;
    private final BufferedImage tubeLightMaskRed;
    private final BufferedImage tubeLightMaskCool;
    private final BufferedImage overheadMaskWarm;
    private final BufferedImage overheadMaskAmber;
    private final BufferedImage overheadMaskCool;
    private final BufferedImage flashlightMask;
    private final BufferedImage playerHaloMask;
    private final Graphics2D lightG;

    private FloorTheme currentTheme = FloorTheme.LEVEL_0_LOBBY;
    private Color ambientDarkness = new Color(5, 5, 10, 190);
    private double elapsedTime = 0;

    public LightSystem() {
        this.lightMap = new BufferedImage(
                MainGame.WINDOW_WIDTH,
                MainGame.WINDOW_HEIGHT,
                BufferedImage.TYPE_INT_ARGB
        );
        this.lightG = lightMap.createGraphics();
        this.puzzleLampOn = AssetLoader.loadImage("/floor1/tiles/lamp_fluorescent_on.png");
        this.puzzleLampOff = AssetLoader.loadImage("/floor1/tiles/lamp_fluorescent_off.png");
        this.lightG.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        this.lightG.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        this.lampFixtureImage = AssetLoader.loadImage("/floor3/props/lamp_fixture.png");
        this.bulkheadAmberImage = AssetLoader.loadImage("/floor2/props/prop_bulkhead_lamp_amber.png");
        this.bulkheadRedImage = AssetLoader.loadImage("/floor2/props/prop_bulkhead_lamp_red.png");
        this.tubeLightMaskWarm = createTubeLightMask(440, 120, 36.0, 205.0, 0x00FFF2C8);
        this.tubeLightMaskAmber = createTubeLightMask(380, 130, 26.0, 175.0, 0x00FFBE74);
        this.tubeLightMaskRed = createTubeLightMask(380, 130, 26.0, 175.0, 0x00FF5848);
        this.tubeLightMaskCool = createTubeLightMask(440, 120, 36.0, 205.0, 0x00DCEEFF);
        this.overheadMaskWarm = createOverheadLightMask(320, 210, 0x00FFF2C8);
        this.overheadMaskAmber = createOverheadLightMask(320, 210, 0x00FFC27A);
        this.overheadMaskCool = createOverheadLightMask(320, 210, 0x00DCEEFF);
        this.flashlightMask = createFlashlightMask(FLASHLIGHT_MASK_W, FLASHLIGHT_MASK_H, FLASHLIGHT_ORIGIN_X);
        this.playerHaloMask = createPlayerHaloMask(160);
    }

    public void update(Room room, double deltaSeconds) {
        update(room, null, deltaSeconds);
    }

    public void update(Room room, Player player, double deltaSeconds) {
        elapsedTime += deltaSeconds;
        if (room != null) {
            for (LightSource light : room.getLights()) {
                light.update(elapsedTime);
            }
        }
        if (player != null) {
            player.syncFlashlightPosition();
            LightSource flashlight = player.getFlashlight();
            if (flashlight != null) {
                double current = flashlight.getAngle();
                double target = player.getTargetFlashlightAngle();
                double diff = Math.atan2(Math.sin(target - current), Math.cos(target - current));
                double blend = 1.0 - Math.exp(-FLASHLIGHT_TURN_SPEED * Math.max(0.0, deltaSeconds));
                flashlight.setAngle(current + diff * blend);
                flashlight.update(elapsedTime);
            }
        }
    }

    public void render(Graphics2D screenG2, Player player, Room room, int camX, int camY) {
        if (room != null && room.getPasswordPuzzle() != null) {
            renderPuzzleLighting(screenG2, player, room, camX, camY);
            return;
        }
        // 1. Reset lightMap with full ambient darkness
        lightG.setComposite(AlphaComposite.Src);
        lightG.setColor(ambientDarkness);
        lightG.fillRect(0, 0, lightMap.getWidth(), lightMap.getHeight());

        // 2. Switch to DstOut so lights erase darkness proportionally to their alpha
        lightG.setComposite(AlphaComposite.DstOut);

        // Carve static room lights (ceiling tubes, etc.)
        if (room != null) {
            for (LightSource light : room.getLights()) {
                drawRoomLightCutout(light, camX, camY);
            }
        }

        // Carve player flashlight beam and close ambient halo
        if (player != null && !player.isDead()) {
            player.syncFlashlightPosition();
            LightSource flashlight = player.getFlashlight();
            if (flashlight != null) {
                drawRoomLightCutout(flashlight, camX, camY);
            }
        }

        // 3. Composite the carved darkness mask onto the main screen
        screenG2.drawImage(lightMap, 0, 0, null);

        // 4. Optional subtle additive/translucent color tint for atmosphere
        drawColorTints(screenG2, player, room, camX, camY);
    }

    private void renderPuzzleLighting(Graphics2D screen, Player player, Room room, int camX, int camY) {
        PasswordPuzzle puzzle = room.getPasswordPuzzle();
        float darkness = puzzle.darkness();
        boolean decayed = puzzle.corruption().showDecay();
        int ambient = decayed ? (puzzle.completed() ? 118 : 155) : 105;
        lightG.setComposite(AlphaComposite.Src);
        lightG.setColor(new Color(0, 0, 0, Math.round(ambient + (255 - ambient) * darkness)));
        lightG.fillRect(0, 0, lightMap.getWidth(), lightMap.getHeight());
        lightG.setComposite(AlphaComposite.DstOut);

        for (int i = 0; i < room.getLights().size(); i++) {
            LightSource lamp = room.getLights().get(i);
            int x = (int) lamp.getWorldX() - camX;
            int y = (int) lamp.getWorldY() - camY;
            float intensity = puzzle.lampIntensity(i);
            drawRadialCutout(x, y, lamp.getRadius(), intensity);
            drawPuzzleFixture(screen, x, y, intensity);
        }
        for (SafeZone zone : puzzle.safeZones()) {
            if (!zone.active()) continue;
            int x = zone.x() - camX;
            int y = zone.y() - camY;
            float intensity = puzzle.corruption().transitioning()
                    ? 0.35f + puzzle.lampIntensity(zone.x()) * 0.64f : (decayed ? 0.89f : 0.98f);
            // The level layout leaves at least 80 pixels of clearance around every fixture.
            // The outer falloff ends before a wall and extends just past the protected radius.
            int radius = zone.radius() + 13;
            RadialGradientPaint gradient = new RadialGradientPaint(x, y, radius,
                    new float[]{0f, 0.55f, 0.83f, 1f}, new Color[]{
                    new Color(0, 0, 0, intensity), new Color(0, 0, 0, intensity * 0.92f),
                    new Color(0, 0, 0, intensity * 0.52f), new Color(0, 0, 0, 0)});
            lightG.setPaint(gradient);
            lightG.fillOval(x - radius, y - radius, radius * 2, radius * 2);
        }
        if (player != null && !player.isDead() && player.getFlashlight() != null && darkness < 1) {
            LightSource flashlight = player.getFlashlight();
            drawFlashlightCutout((float) flashlight.getWorldX() - camX, (float) flashlight.getWorldY() - camY,
                    flashlight.getRadius(), flashlight.getAngle(), flashlight.getCurrentIntensity() * (1 - darkness));
        }
        screen.drawImage(lightMap, 0, 0, null);
        Graphics2D glow = (Graphics2D) screen.create();
        try {
            for (SafeZone zone : puzzle.safeZones()) {
                if (!zone.active()) continue;
                int x = zone.x() - camX;
                int y = zone.y() - camY;
                int radius = zone.radius() + 13;
                Color tint = decayed ? new Color(223, 215, 193, 39) : new Color(255, 239, 190, 48);
                glow.setPaint(new RadialGradientPaint(x, y, radius, new float[]{0, 1},
                        new Color[]{tint, new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 0)}));
                glow.fillOval(x - radius, y - radius, radius * 2, radius * 2);
                drawPuzzleFixture(glow, x, y - 26, 1);
            }
        } finally {
            glow.dispose();
        }
    }

    private void drawPuzzleFixture(Graphics2D g, int x, int y, float intensity) {
        BufferedImage lamp = intensity > 0.2f ? puzzleLampOn : puzzleLampOff;
        if (lamp != null) g.drawImage(lamp, x - 23, y - 5, 46, 10, null);
    }

    private void drawRadialCutout(float sx, float sy, float radius, float intensity) {
        if (radius <= 0 || intensity <= 0) return;
        int maxAlpha = (int) (255 * Math.min(1f, intensity));

        RadialGradientPaint paint = new RadialGradientPaint(
                sx, sy, radius,
                new float[]{0f, 0.55f, 1f},
                new Color[]{
                        new Color(0, 0, 0, maxAlpha),
                        new Color(0, 0, 0, (int) (maxAlpha * 0.5f)),
                        new Color(0, 0, 0, 0)
                }
        );
        lightG.setPaint(paint);
        lightG.fillOval((int) (sx - radius), (int) (sy - radius), (int) (radius * 2), (int) (radius * 2));
    }

    private void drawRoomLightCutout(LightSource light, int camX, int camY) {
        float sx = (float) (light.getWorldX() - camX);
        float sy = (float) (light.getWorldY() - camY);
        float intensity = light.getCurrentIntensity();

        if (light.getType() == LightSource.Type.FLUORESCENT_TUBE) {
            Composite oldComp = lightG.getComposite();
            lightG.setComposite(AlphaComposite.getInstance(AlphaComposite.DST_OUT, intensity));

            BufferedImage mask = getTubeMaskForCurrentTheme();
            int drawX = Math.round(sx - mask.getWidth() / 2.0f);
            int drawY = Math.round(sy - 10); // Bottom edge of lampFixtureImage (sy - 20 + 12)
            lightG.drawImage(mask, drawX, drawY, null);

            lightG.setComposite(oldComp);
        } else if (light.getType() == LightSource.Type.BULKHEAD_AMBER
                || light.getType() == LightSource.Type.BULKHEAD_RED) {
            Composite oldComp = lightG.getComposite();
            lightG.setComposite(AlphaComposite.getInstance(AlphaComposite.DST_OUT, intensity));

            BufferedImage mask = light.getType() == LightSource.Type.BULKHEAD_RED
                    ? tubeLightMaskRed : tubeLightMaskAmber;
            int drawX = Math.round(sx - mask.getWidth() / 2.0f);
            int drawY = Math.round(sy - 6);
            lightG.drawImage(mask, drawX, drawY, null);

            lightG.setComposite(oldComp);
        } else if (light.getType() == LightSource.Type.OVERHEAD_PANEL) {
            Composite oldComp = lightG.getComposite();
            lightG.setComposite(AlphaComposite.getInstance(AlphaComposite.DST_OUT, intensity));

            BufferedImage overheadMask = getOverheadMaskForCurrentTheme();
            int drawW = Math.round(light.getRadius() * 2.0f);
            int drawH = Math.round(light.getRadius() * 1.32f); // Oblique foreshortening on floor
            int drawX = Math.round(sx - drawW / 2.0f);
            int drawY = Math.round(sy - drawH / 2.0f);
            lightG.drawImage(overheadMask, drawX, drawY, drawW, drawH, null);

            lightG.setComposite(oldComp);
        } else if (light.getType() == LightSource.Type.FLASHLIGHT) {
            drawFlashlightCutout(sx, sy, light.getRadius(), light.getAngle(), intensity);
        } else {
            drawRadialCutout(sx, sy, light.getRadius(), intensity);
        }
    }

    private void drawFlashlightCutout(float sx, float sy, float beamLength, double angle, float intensity) {
        if (intensity <= 0) return;

        // Soft personal glow around the player so the flashlight origin isn't in pitch shadow
        drawRadialCutout(sx, sy, PLAYER_HALO_RADIUS, intensity * 0.78f);

        if (flashlightMask == null || beamLength <= 0) return;

        double maxMaskDist = FLASHLIGHT_MASK_W - FLASHLIGHT_ORIGIN_X;
        double scale = beamLength / maxMaskDist;
        int drawW = Math.round((float) (FLASHLIGHT_MASK_W * scale));
        int drawH = Math.round((float) (FLASHLIGHT_MASK_H * scale));
        int drawOriginX = Math.round((float) (FLASHLIGHT_ORIGIN_X * scale));

        Composite oldComp = lightG.getComposite();
        AffineTransform oldTx = lightG.getTransform();
        try {
            lightG.setComposite(AlphaComposite.getInstance(AlphaComposite.DST_OUT, Math.min(1f, intensity)));
            lightG.translate(sx, sy);
            lightG.rotate(angle);
            lightG.drawImage(flashlightMask, -drawOriginX, -drawH / 2, drawW, drawH, null);
        } finally {
            lightG.setTransform(oldTx);
            lightG.setComposite(oldComp);
        }
    }

    private void drawFlashlightTint(Graphics2D screenG2, LightSource flashlight, int camX, int camY) {
        float intensity = flashlight.getCurrentIntensity();
        if (intensity <= 0) return;

        float sx = (float) (flashlight.getWorldX() - camX);
        float sy = (float) (flashlight.getWorldY() - camY);

        if (playerHaloMask != null) {
            int haloSize = Math.round(PLAYER_HALO_RADIUS * 1.6f);
            screenG2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.10f * intensity));
            screenG2.drawImage(playerHaloMask, Math.round(sx - haloSize / 2f), Math.round(sy - haloSize / 2f),
                    haloSize, haloSize, null);
        }

        if (flashlightMask != null && flashlight.getRadius() > 0) {
            double maxMaskDist = FLASHLIGHT_MASK_W - FLASHLIGHT_ORIGIN_X;
            double scale = flashlight.getRadius() / maxMaskDist;
            int drawW = Math.round((float) (FLASHLIGHT_MASK_W * scale));
            int drawH = Math.round((float) (FLASHLIGHT_MASK_H * scale));
            int drawOriginX = Math.round((float) (FLASHLIGHT_ORIGIN_X * scale));

            AffineTransform oldTx = screenG2.getTransform();
            Object oldInterp = screenG2.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
            try {
                screenG2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                screenG2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.17f * intensity));
                screenG2.translate(sx, sy);
                screenG2.rotate(flashlight.getAngle());
                screenG2.drawImage(flashlightMask, -drawOriginX, -drawH / 2, drawW, drawH, null);
            } finally {
                screenG2.setTransform(oldTx);
                if (oldInterp != null) {
                    screenG2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, oldInterp);
                }
            }
        }
    }

    private void drawColorTints(Graphics2D screenG2, Player player, Room room, int camX, int camY) {
        Composite oldComp = screenG2.getComposite();

        if (room != null) {
            for (LightSource light : room.getLights()) {
                if (light.getType() == LightSource.Type.FLUORESCENT_TUBE) {
                    int sx = (int) (light.getWorldX() - camX);
                    int sy = (int) (light.getWorldY() - camY);
                    float intensity = light.getCurrentIntensity();
                    BufferedImage tubeMask = getTubeMaskForCurrentTheme();

                    // 1. Subtle floor-themed tint across the flared cone
                    int maskX = Math.round(sx - tubeMask.getWidth() / 2.0f);
                    int maskY = Math.round(sy - 10);
                    screenG2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.14f * intensity));
                    screenG2.drawImage(tubeMask, maskX, maskY, null);

                    // 2. Draw the fixture sprite at full opacity, then dim it if flickering
                    screenG2.setComposite(oldComp);
                    if (lampFixtureImage != null) {
                        int fx = sx - 36;
                        int fy = sy - 20;
                        screenG2.drawImage(lampFixtureImage, fx, fy, 72, 12, null);

                        if (intensity < 0.99f) {
                            int dimAlpha = Math.min(200, Math.round((1f - intensity) * 200));
                            screenG2.setColor(new Color(5, 5, 10, dimAlpha));
                            screenG2.fillRect(fx, fy, 72, 12);
                        }
                    }
                } else if (light.getType() == LightSource.Type.BULKHEAD_AMBER
                        || light.getType() == LightSource.Type.BULKHEAD_RED) {
                    int sx = (int) (light.getWorldX() - camX);
                    int sy = (int) (light.getWorldY() - camY);
                    float intensity = light.getCurrentIntensity();
                    boolean red = light.getType() == LightSource.Type.BULKHEAD_RED;
                    BufferedImage mask = red ? tubeLightMaskRed : tubeLightMaskAmber;
                    BufferedImage fixture = red ? bulkheadRedImage : bulkheadAmberImage;

                    int maskX = Math.round(sx - mask.getWidth() / 2.0f);
                    int maskY = Math.round(sy - 6);
                    float tintAlpha = (red ? 0.24f : 0.18f) * intensity;
                    screenG2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                            Math.min(1f, tintAlpha)));
                    screenG2.drawImage(mask, maskX, maskY, null);

                    screenG2.setComposite(oldComp);
                    if (fixture != null) {
                        screenG2.drawImage(fixture, sx - 10, sy - 22, 20, 32, null);
                    }
                } else if (light.getType() == LightSource.Type.OVERHEAD_PANEL) {
                    int sx = (int) (light.getWorldX() - camX);
                    int sy = (int) (light.getWorldY() - camY);
                    float intensity = light.getCurrentIntensity();
                    BufferedImage overheadMask = getOverheadMaskForCurrentTheme();

                    int drawW = Math.round(light.getRadius() * 2.0f);
                    int drawH = Math.round(light.getRadius() * 1.32f);
                    int drawX = Math.round(sx - drawW / 2.0f);
                    int drawY = Math.round(sy - drawH / 2.0f);

                    // Floor-themed fluorescent/industrial cast on the floor below ceiling lights
                    screenG2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.12f * intensity));
                    screenG2.drawImage(overheadMask, drawX, drawY, drawW, drawH, null);

                    // Subtle brighter hotspot at the center of the light pool
                    int coreW = Math.round(drawW * 0.55f);
                    int coreH = Math.round(drawH * 0.55f);
                    screenG2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.06f * intensity));
                    screenG2.drawImage(overheadMask, sx - coreW / 2, sy - coreH / 2, coreW, coreH, null);
                } else if (light.getType() == LightSource.Type.POINT) {
                    float sx = (float) (light.getWorldX() - camX);
                    float sy = (float) (light.getWorldY() - camY);
                    float radius = light.getRadius();
                    float intensity = light.getCurrentIntensity();
                    Color c = light.getTint() != null ? light.getTint() : new Color(255, 235, 190);
                    if (radius > 0 && intensity > 0) {
                        int alpha = Math.min(85, Math.round(62 * intensity));
                        RadialGradientPaint paint = new RadialGradientPaint(
                                sx, sy, radius,
                                new float[]{0f, 0.5f, 1f},
                                new Color[]{
                                        new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha),
                                        new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha / 3),
                                        new Color(c.getRed(), c.getGreen(), c.getBlue(), 0)
                                }
                        );
                        screenG2.setComposite(oldComp);
                        screenG2.setPaint(paint);
                        screenG2.fillOval(Math.round(sx - radius), Math.round(sy - radius),
                                Math.round(radius * 2), Math.round(radius * 2));
                    }
                } else if (light.getType() == LightSource.Type.FLASHLIGHT) {
                    drawFlashlightTint(screenG2, light, camX, camY);
                }
            }
        }

        if (player != null && !player.isDead() && player.getFlashlight() != null) {
            drawFlashlightTint(screenG2, player.getFlashlight(), camX, camY);
        }

        screenG2.setComposite(oldComp);
    }

    /** Pre-bakes a dual-cone tactical flashlight beam (bright focused hotspot + soft wide spill). */
    private BufferedImage createFlashlightMask(int w, int h, double originX) {
        BufferedImage mask = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        double cy = h / 2.0;
        double maxDist = w - originX;
        double outerHalfAngle = Math.toRadians(31.0);
        double innerHalfAngle = Math.toRadians(14.5);
        double lensGlowRadius = 32.0;

        for (int y = 0; y < h; y++) {
            double dy = y - cy;
            for (int x = 0; x < w; x++) {
                double dx = x - originX;
                double dist = Math.hypot(dx, dy);
                if (dist >= maxDist) continue;

                double normDist = dist / maxDist;
                double theta = Math.abs(Math.atan2(dy, dx));

                double spill = 0.0;
                if (theta < outerHalfAngle) {
                    double a = 1.0 - theta / outerHalfAngle;
                    double angFade = a * a * (3.0 - 2.0 * a);
                    double radFade = Math.pow(1.0 - normDist, 1.45);
                    spill = angFade * radFade * 0.70;
                }

                double hotspot = 0.0;
                if (theta < innerHalfAngle) {
                    double b = 1.0 - theta / innerHalfAngle;
                    double angFade = b * b * (3.0 - 2.0 * b);
                    double radFade = Math.pow(1.0 - normDist, 1.05);
                    hotspot = angFade * radFade * 0.65;
                }

                double lensGlow = 0.0;
                if (dist < lensGlowRadius) {
                    double g = 1.0 - dist / lensGlowRadius;
                    lensGlow = g * g * (3.0 - 2.0 * g) * 0.60;
                }

                double combined = Math.min(1.0, spill + hotspot + lensGlow);
                if (combined <= 0.002) continue;

                // Blend warmer spill into crisp warm-white core hotspot
                double hotMix = Math.min(1.0, (hotspot + lensGlow * 0.5) * 1.4);
                int r = 255;
                int g = (int) Math.round(234.0 + (249.0 - 234.0) * hotMix);
                int b = (int) Math.round(184.0 + (232.0 - 184.0) * hotMix);
                int alpha = (int) Math.round(255.0 * combined);
                mask.setRGB(x, y, (alpha << 24) | (r << 16) | (g << 8) | b);
            }
        }
        return mask;
    }

    /** Pre-bakes a soft circular warm ambient halo around the player. */
    private BufferedImage createPlayerHaloMask(int size) {
        BufferedImage mask = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        double radius = size / 2.0;

        for (int y = 0; y < size; y++) {
            double ny = (y - radius) / radius;
            for (int x = 0; x < size; x++) {
                double nx = (x - radius) / radius;
                double dist = Math.hypot(nx, ny);
                if (dist >= 1.0) continue;

                double t = 1.0 - dist;
                double falloff = t * t * (3.0 - 2.0 * t);
                int alpha = (int) Math.round(255.0 * Math.pow(falloff, 1.35));
                mask.setRGB(x, y, (alpha << 24) | 0x00FFF0C4);
            }
        }
        return mask;
    }

    /** Pre-bakes a soft, oblique elliptical tinted light mask for overhead ceiling panels. */
    private BufferedImage createOverheadLightMask(int w, int h, int rgbHex) {
        BufferedImage mask = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        double rx = w / 2.0;
        double ry = h / 2.0;

        for (int y = 0; y < h; y++) {
            double ny = (y - ry) / ry;
            for (int x = 0; x < w; x++) {
                double nx = (x - rx) / rx;
                // Slightly squarish superellipse (exponent 2.4) evokes rectangular ceiling panels
                double dist = Math.pow(Math.pow(Math.abs(nx), 2.4) + Math.pow(Math.abs(ny), 2.4), 1.0 / 2.4);
                if (dist >= 1.0) continue;

                double t = 1.0 - dist;
                double falloff = t * t * (3.0 - 2.0 * t); // smoothstep
                int alpha = (int) Math.round(255.0 * Math.pow(falloff, 1.15));
                mask.setRGB(x, y, (alpha << 24) | rgbHex);
            }
        }
        return mask;
    }

    private BufferedImage createTubeLightMask(int w, int h, double topHalfW, double botHalfW, int rgbHex) {
        BufferedImage mask = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        double cx = w / 2.0;

        for (int y = 0; y < h; y++) {
            double t = (double) y / (h - 1);
            double halfW = topHalfW + (botHalfW - topHalfW) * Math.pow(t, 0.85);
            double vFade = Math.pow(1.0 - t, 1.25);

            for (int x = 0; x < w; x++) {
                double normX = Math.abs(x - cx) / halfW;
                if (normX >= 1.0) continue;

                double edge = Math.min(1.0, (1.0 - normX) / 0.60);
                double hFade = edge * edge * (3.0 - 2.0 * edge);

                int alpha = (int) Math.round(255.0 * vFade * hFade);
                mask.setRGB(x, y, (alpha << 24) | rgbHex);
            }
        }
        return mask;
    }

    private BufferedImage getTubeMaskForCurrentTheme() {
        return currentTheme == FloorTheme.LEVEL_3_OFFICE ? tubeLightMaskCool : tubeLightMaskWarm;
    }

    private BufferedImage getOverheadMaskForCurrentTheme() {
        return switch (currentTheme) {
            case LEVEL_2_PIPEDREAM -> overheadMaskAmber;
            case LEVEL_3_OFFICE -> overheadMaskCool;
            default -> overheadMaskWarm;
        };
    }

    /** Updates the active floor lighting theme. */
    public void setTheme(FloorTheme theme) {
        if (theme != null) {
            this.currentTheme = theme;
        }
    }

    public void setAmbientDarkness(Color color) {
        ambientDarkness = color;
    }

    public void dispose() {
        lightG.dispose();
    }
}

