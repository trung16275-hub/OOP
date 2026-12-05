package screens.render;

import game.GameClock;
import game.MainGame;
import map.Direction;
import map.Room;
import map.RoomDecal;
import map.TileType;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * Renders room floor tiles, deterministic wear variation, 2.5D walls and pillars,
 * wall/floor decals, wall ambient occlusion, foreground lower walls, and the exit portal.
 */
public final class RoomRenderer {
    private static final Color FLOOR_COLOR = new Color(82, 82, 82);
    private static final Color DOOR_CLOSED_COLOR = new Color(139, 128, 0);

    private final EnvironmentSpriteCache sprites;

    public RoomRenderer(EnvironmentSpriteCache sprites) {
        this.sprites = sprites;
    }

    public void renderRoom(Graphics2D g2, Room room, int camX, int camY) {
        int tileSize = Room.TILE_SIZE;
        BufferedImage portalImg = sprites.getImage(sprites.getPortalSpritePath());
        BufferedImage baseFloor = sprites.getBaseFloorImage();
        BufferedImage doorClosed = sprites.getDoorClosedImage();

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
                        BufferedImage overrideImg = floorOverride != null ? sprites.getImage(floorOverride) : null;
                        if (overrideImg != null) {
                            g2.drawImage(overrideImg, px, py, tileSize, tileSize, null);
                            if (floorOverride.contains("carpet") || floorOverride.contains("concrete")) {
                                renderFloorVariation(g2, room, x, y, px, py, tileSize);
                            }
                        } else if (baseFloor != null) {
                            g2.drawImage(baseFloor, px, py, tileSize, tileSize, null);
                            renderFloorVariation(g2, room, x, y, px, py, tileSize);
                        } else {
                            g2.setColor(FLOOR_COLOR);
                            g2.fillRect(px, py, tileSize, tileSize);
                        }
                    }
                    case DOOR_CLOSED -> {
                        if (doorClosed != null) {
                            g2.drawImage(doorClosed, px, py, tileSize, tileSize, null);
                        } else {
                            g2.setColor(DOOR_CLOSED_COLOR);
                            g2.fillRect(px, py, tileSize, tileSize);
                        }
                    }
                }
            }
        }
        renderDecals(g2, room.getWallDecals(), camX, camY);

        // The portal spans the four center tiles set by Room.spawnPortal().
        int centerX = room.getWidth() / 2;
        int centerY = room.getHeight() / 2;
        if (portalImg != null && room.getTile(centerX, centerY) == TileType.PORTAL) {
            double pulse = 0.5 + 0.5 * Math.sin(GameClock.millis() / 210.0);
            int px = (centerX - 1) * tileSize;
            int py = (centerY - 1) * tileSize;
            int size = 2 * tileSize;
            g2.setColor(new Color(145, 95, 240, (int) Math.round(40 + 45 * pulse)));
            g2.fillOval(px - 8, py - 8, size + 16, size + 16);
            g2.drawImage(portalImg, px, py, size, size, null);
        }
    }

    public void renderForegroundLowerWalls(Graphics2D g2, Room room, int camX, int camY) {
        int tileSize = Room.TILE_SIZE;
        BufferedImage doorClosed = sprites.getDoorClosedImage();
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
                    if (doorClosed != null) {
                        g2.drawImage(doorClosed, px, py, tileSize, tileSize, null);
                    } else {
                        g2.setColor(DOOR_CLOSED_COLOR);
                        g2.fillRect(px, py, tileSize, tileSize);
                    }
                }
            }
        }
    }

    public void renderWallAmbientOcclusion(Graphics2D g2, Room room, int camX, int camY) {
        int ts = Room.TILE_SIZE;
        BufferedImage aoNorth = sprites.getAoNorthImage();
        BufferedImage aoWest = sprites.getAoWestImage();
        BufferedImage aoEast = sprites.getAoEastImage();
        BufferedImage aoSouth = sprites.getAoSouthImage();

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
                    g2.drawImage(aoNorth, px, py, null);
                }
                if (!isWalkable(room, x - 1, y)) {
                    g2.drawImage(aoWest, px, py, null);
                }
                if (!isWalkable(room, x + 1, y)) {
                    g2.drawImage(aoEast, px + ts - aoEast.getWidth(), py, null);
                }
                if (!isWalkable(room, x, y + 1)) {
                    g2.drawImage(aoSouth, px, py + ts - aoSouth.getHeight(), null);
                }
            }
        }
    }

    public void renderDecals(Graphics2D g2, List<RoomDecal> decals, int camX, int camY) {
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
            BufferedImage img = sprites.getImage(decal.spritePath());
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
                img = sprites.getImage(wallOverride);
            }
            if (img == null) {
                int relY = y - padY;
                switch (relY) {
                    case 1 -> img = sprites.getWallTopRimImage() != null
                            ? sprites.getWallTopRimImage() : sprites.getWallBorderTopImage();
                    case 2 -> img = sprites.getBaseWallImage();
                    case 3 -> img = sprites.getWallBotRimImage();
                }
            }
        }
        // Extended West/East Hallway Wallpaper Rims (all the way to x = 0 and x = w - 1)
        else if (((x <= padX + 1) || (x >= w - padX - 2))
                && (y == doorY - 3 || y == doorY - 2)
                && isWalkable(room, x, doorY)) {
            if (y == doorY - 3) img = sprites.getWallTopRimImage();
            else if (y == doorY - 2) img = sprites.getWallBotRimImage();
        }
        // 2. Interior 2.5D Structural Pillars & Partitions (south-facing wallpaper facade)
        else if (x >= padX + 2 && x <= w - padX - 3 && y >= padY + 4 && y <= h - padY - 3
                && openSouth && !openNorth) {
            img = wallOverride != null ? sprites.getImage(wallOverride) : sprites.getWallBotRimImage();
            interiorFacade = true;
        } else if (x >= padX + 2 && x <= w - padX - 3 && y >= padY + 4 && y <= h - padY - 3
                && !openSouth && !openNorth && isWalkable(room, x, y + 2)) {
            img = wallOverride != null ? sprites.getImage(wallOverride) : sprites.getBaseWallImage();
            interiorFacade = true;
        } else {
            // 3. Autotiling / Neighbor Checking (perimeter walls & upper pillar caps)
            if (openNorth && openWest) img = sprites.getWallCornerTopLeftImage();
            else if (openNorth && openEast) img = sprites.getWallCornerTopRightImage();
            else if (openSouth && openWest) img = sprites.getWallCornerBottomLeftImage();
            else if (openSouth && openEast) img = sprites.getWallCornerBottomRightImage();
            else if (openWest) img = sprites.getWallBorderLeftImage();
            else if (openEast) img = sprites.getWallBorderRightImage();
            else if (openNorth) img = sprites.getWallBorderTopImage();
            else if (openSouth) img = sprites.getWallBorderBottomImage();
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

    /** Adds deterministic per-tile shade variation and cross-seam wear patches to break the flat grid. */
    private void renderFloorVariation(Graphics2D g2, Room room, int x, int y, int px, int py, int tileSize) {
        int h = (x + room.getGridX() * 31) * 73856093 ^ (y + room.getGridY() * 31) * 19349663;
        int mod = Math.floorMod(h, 100);

        if (mod < 30) {
            int alpha = 8 + (mod % 12);
            g2.setColor(new Color(18, 14, 6, alpha));
            g2.fillRect(px, py, tileSize, tileSize);
        }

        BufferedImage floorWearPatch = sprites.getFloorWearPatch();
        if (floorWearPatch != null && mod >= 88) {
            int ox = ((h >>> 8) & 15) - 8;
            int oy = ((h >>> 12) & 15) - 8;
            g2.drawImage(floorWearPatch, px - 8 + ox, py - 8 + oy, null);
        }
    }

    private static void drawDecalImage(Graphics2D g2, BufferedImage img, RoomDecal decal) {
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

    private static boolean isWalkable(Room room, int x, int y) {
        if (room == null || x < 0 || x >= room.getWidth() || y < 0 || y >= room.getHeight()) {
            return false;
        }
        TileType type = room.getTile(x, y);
        return type == TileType.FLOOR || type == TileType.DOOR_OPEN
                || type == TileType.DOOR_CLOSED || type == TileType.PORTAL;
    }

    private static boolean isLowerWallBorder(Room room, int x, int y) {
        if (room == null || x < 0 || x >= room.getWidth() || y < 0 || y >= room.getHeight()) {
            return false;
        }
        return room.getTile(x, y) == TileType.WALL
                && isWalkable(room, x, y - 1)
                && !isWalkable(room, x, y + 1);
    }

    private static boolean isForegroundLowerWallTile(Room room, int x, int y) {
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
}
