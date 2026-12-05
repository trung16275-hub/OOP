package map.layout;

import map.Room;
import map.RoomDecal;
import map.TileType;
import map.WorldMap;

import java.util.Random;

/**
 * Applies Floor 1 ("The Lobby") liminal architecture: 2.5D structural interior pillars,
 * floor drains and expansion seams, damp carpet decals, and weathered yellow wallpaper.
 */
public final class Floor1LayoutBuilder {

    private Floor1LayoutBuilder() {
    }

    /** Populates pillars, floor stains/drains, and weathered wall accents on a Floor 1 room. */
    public static void applyLayout(Room room, Random rand, WorldMap worldMap) {
        if (room == null) {
            return;
        }

        Room.RoomType type = room.getRoomType();
        if (type == Room.RoomType.SPAWN) {
            decorateRoom(room, rand, worldMap, true);
            return;
        }

        if (type == Room.RoomType.BOSS) {
            placeBossPillars(room, rand);
        } else {
            placeNormalPillars(room, rand);
        }

        decorateRoom(room, rand, worldMap, false);
    }

    private static void placeBossPillars(Room room, Random rand) {
        int innerMinX = room.getPadX() + 4;
        int innerMaxX = room.getWidth() - room.getPadX() - 5;
        int innerMinY = room.getPadY() + 6;
        int innerMaxY = room.getHeight() - room.getPadY() - 5;

        int offsetX = 5;
        int offsetY = 2;
        placeInteriorWallBlock(room, innerMinX + offsetX, innerMinY + offsetY, 3, 2, 4, rand);
        placeInteriorWallBlock(room, innerMaxX - offsetX - 2, innerMinY + offsetY, 3, 2, 4, rand);
        placeInteriorWallBlock(room, innerMinX + offsetX, innerMaxY - offsetY - 1, 3, 2, 4, rand);
        placeInteriorWallBlock(room, innerMaxX - offsetX - 2, innerMaxY - offsetY - 1, 3, 2, 4, rand);
    }

    private static void placeNormalPillars(Room room, Random rand) {
        int innerMinX = room.getPadX() + 4;
        int innerMaxX = room.getWidth() - room.getPadX() - 5;
        int innerMinY = room.getPadY() + 6;
        int innerMaxY = room.getHeight() - room.getPadY() - 5;
        int availW = innerMaxX - innerMinX + 1;

        if (room.getRoomSize() == Room.RoomSize.SMALL) {
            int variant = rand.nextInt(3);
            if (variant == 0) {
                placeInteriorWallBlock(room, innerMinX + 1, innerMinY + 1, 2, 2, 2, rand);
            } else if (variant == 1) {
                placeInteriorWallBlock(room, innerMaxX - 2, innerMinY + 1, 2, 2, 2, rand);
            } else {
                int x = rand.nextBoolean() ? innerMinX + 1 : innerMaxX - 2;
                placeInteriorWallBlock(room, x, innerMinY + 1, 3, 2, 2, rand);
            }
            return;
        }

        if (room.getRoomSize() == Room.RoomSize.BIG) {
            int variant = rand.nextInt(3);
            int qx1 = innerMinX + 5;
            int qx3 = innerMaxX - 7;
            int qy1 = innerMinY + 2;
            int qy2 = innerMaxY - 3;
            if (variant == 0) {
                placeInteriorWallBlock(room, qx1, qy1, 3, 2, 3, rand);
                placeInteriorWallBlock(room, qx3, qy1, 3, 2, 3, rand);
                placeInteriorWallBlock(room, qx1, qy2, 3, 2, 3, rand);
                placeInteriorWallBlock(room, qx3, qy2, 3, 2, 3, rand);
            } else if (variant == 1) {
                placeInteriorWallBlock(room, qx1, qy1 + 1, 5, 2, 3, rand);
                placeInteriorWallBlock(room, qx3 - 2, qy1 + 1, 5, 2, 3, rand);
                placeInteriorWallBlock(room, innerMinX + availW / 2 - 3, qy2 - 1, 6, 2, 3, rand);
            } else {
                placeInteriorWallBlock(room, qx1 + 1, qy1, 3, 3, 3, rand);
                placeInteriorWallBlock(room, qx3 - 1, qy1, 3, 3, 3, rand);
                placeInteriorWallBlock(room, qx1 + 1, qy2 - 1, 3, 3, 3, rand);
                placeInteriorWallBlock(room, qx3 - 1, qy2 - 1, 3, 3, 3, rand);
            }
            return;
        }

        int variant = rand.nextInt(5);
        switch (variant) {
            case 0 -> {
                placeInteriorWallBlock(room, innerMinX + 4, innerMinY + 3, 2, 2, 2, rand);
                placeInteriorWallBlock(room, innerMaxX - 5, innerMinY + 3, 2, 2, 2, rand);
            }
            case 1 -> {
                boolean flip = rand.nextBoolean();
                int topX = flip ? innerMinX + 3 : innerMaxX - 6;
                int botX = flip ? innerMaxX - 6 : innerMinX + 3;
                placeInteriorWallBlock(room, topX, innerMinY + 1, 4, 2, 2, rand);
                placeInteriorWallBlock(room, botX, innerMaxY - 2, 4, 2, 2, rand);
            }
            case 2 -> {
                boolean flip = rand.nextBoolean();
                int pairY = flip ? innerMinY + 1 : innerMaxY - 2;
                int singleY = flip ? innerMaxY - 1 : innerMinY;
                placeInteriorWallBlock(room, innerMinX + 3, pairY, 2, 2, 2, rand);
                placeInteriorWallBlock(room, innerMaxX - 4, pairY, 2, 2, 2, rand);
                placeInteriorWallBlock(room, innerMinX + availW / 2 - 1, singleY, 2, 2, 2, rand);
            }
            case 3 -> {
                placeInteriorWallBlock(room, innerMinX + 2, innerMinY + 3, 3, 2, 2, rand);
                placeInteriorWallBlock(room, innerMaxX - 4, innerMinY + 3, 3, 2, 2, rand);
                int colX = rand.nextBoolean() ? innerMinX + 8 : innerMaxX - 6;
                placeInteriorWallBlock(room, colX, innerMinY, 2, 2, 2, rand);
            }
            default -> {
                placeInteriorWallBlock(room, innerMinX + 3, innerMinY + 1, 3, 2, 2, rand);
                placeInteriorWallBlock(room, innerMaxX - 4, innerMinY + 2, 2, 3, 2, rand);
                placeInteriorWallBlock(room, innerMinX + 7, innerMaxY - 2, 2, 2, 2, rand);
            }
        }
    }

    private static void placeInteriorWallBlock(Room room, int startTx, int startTy,
                                               int blockW, int blockH, int centerRadius, Random rand) {
        if (blockW < 2 || blockH < 2) {
            return;
        }
        for (int tx = startTx - 1; tx <= startTx + blockW; tx++) {
            for (int ty = startTy - 1; ty <= startTy + blockH; ty++) {
                boolean insideBlock = tx >= startTx && tx < startTx + blockW
                        && ty >= startTy && ty < startTy + blockH;
                if (insideBlock) {
                    if (room.isInDoorCorridor(tx, ty)
                            || room.isCenterSafeZone(tx, ty, centerRadius)
                            || room.getTile(tx, ty) != TileType.FLOOR) {
                        return;
                    }
                } else if (room.getTile(tx, ty) == TileType.WALL) {
                    return;
                }
            }
        }

        room.addPillarCenter((2 * startTx + blockW) * Room.TILE_SIZE / 2,
                (2 * startTy + blockH) * Room.TILE_SIZE / 2);

        String[] pillarBottomVariants = {
                "/floor1/tiles_addon/wall_wallpaper_torn_a.png",
                "/floor1/tiles_addon/wall_wallpaper_torn_b.png",
                "/floor1/tiles_addon/wall_wallpaper_water_stain.png"
        };

        for (int tx = startTx; tx < startTx + blockW; tx++) {
            for (int ty = startTy; ty < startTy + blockH; ty++) {
                room.setTile(tx, ty, TileType.WALL);
                if (ty == startTy + blockH - 1 && rand.nextInt(10) < 3) {
                    room.setWallTileOverride(tx, ty,
                            pillarBottomVariants[rand.nextInt(pillarBottomVariants.length)]);
                } else if (blockH >= 3 && ty == startTy + 1 && rand.nextInt(10) < 4) {
                    room.setWallTileOverride(tx, ty, "/floor1/tiles/wall_grime.png");
                }
            }
        }
    }

    private static void decorateRoom(Room room, Random rand, WorldMap worldMap, boolean isSpawn) {
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int floorMinY = room.getPadY() + 4;
        int floorMaxY = room.getHeight() - room.getPadY() - 3;
        int ts = Room.TILE_SIZE;
        boolean isBoss = room.getRoomType() == Room.RoomType.BOSS;
        boolean nearBoss = worldMap != null && worldMap.isConnectedToBoss(room);

        if (!isSpawn && rand.nextInt(10) < 6) {
            int seamX = floorMinX + 2 + rand.nextInt(Math.max(1, floorMaxX - floorMinX - 3));
            for (int ty = floorMinY; ty <= floorMaxY; ty++) {
                if (room.getTile(seamX, ty) == TileType.FLOOR) {
                    room.setFloorTileOverride(seamX, ty, "/floor1/tiles/tile_floor_expansion_joint.png");
                }
            }
        }

        int floorVariantCount = room.getRoomSize() == Room.RoomSize.BIG ? 16 : (isSpawn ? 4 : 9);
        String[] floorTileVariants = {
                "/floor1/tiles/tile_floor_cracked.png",
                "/floor1/tiles/tile_floor_stained.png",
                "/floor1/tiles/tile_floor_drain_grate.png"
        };
        for (int i = 0; i < floorVariantCount; i++) {
            int tx = floorMinX + rand.nextInt(Math.max(1, floorMaxX - floorMinX + 1));
            int ty = floorMinY + rand.nextInt(Math.max(1, floorMaxY - floorMinY + 1));
            if (room.getTile(tx, ty) != TileType.FLOOR || room.getFloorTileOverride(tx, ty) != null) {
                continue;
            }
            int pick = rand.nextInt(10);
            String tile = pick < 5 ? floorTileVariants[0]
                    : (pick < 8 ? floorTileVariants[1] : floorTileVariants[2]);
            room.setFloorTileOverride(tx, ty, tile);
        }

        String[] normalDecals = {
                "/floor1/tiles_addon/tile_floor_damp_carpet.png",
                "/floor1/tiles_addon/tile_floor_ceiling_leak_puddle.png",
                "/floor1/tiles_addon/tile_floor_scuff_marks.png",
                "/floor1/tiles_addon/tile_floor_air_vent_clean.png",
                "/floor1/tiles_addon/tile_floor_stain_mold.png",
                "/floor1/tiles_addon/tile_floor_stain_burn.png"
        };
        String[] eerieDecals = {
                "/floor1/tiles_addon/tile_floor_air_vent_corrupted.png",
                "/floor1/tiles_addon/tile_floor_stain_ichor.png",
                "/floor1/tiles_addon/tile_floor_stain_mold.png",
                "/floor1/tiles_addon/tile_floor_ceiling_leak_puddle.png"
        };

        int decalCount = isSpawn ? 4 : (room.getRoomSize() == Room.RoomSize.BIG ? 12 : 7);
        for (int i = 0; i < decalCount; i++) {
            int tx = floorMinX + rand.nextInt(Math.max(1, floorMaxX - floorMinX + 1));
            int ty = floorMinY + rand.nextInt(Math.max(1, floorMaxY - floorMinY + 1));
            if (room.isTileSolid(tx, ty)) {
                continue;
            }
            boolean useEerie = !isSpawn && (isBoss || nearBoss) && rand.nextInt(10) < 4;
            String sprite = useEerie
                    ? eerieDecals[rand.nextInt(eerieDecals.length)]
                    : normalDecals[rand.nextInt(normalDecals.length)];
            int size = sprite.contains("damp_carpet") || sprite.contains("mold") ? 40 : ts;
            float alpha = sprite.contains("vent") ? 0.90f
                    : (sprite.contains("damp_carpet") || sprite.contains("mold") ? 0.52f : 0.72f);
            room.addFloorDecal(new RoomDecal(sprite, tx * ts, ty * ts, size, size,
                    sprite.contains("vent") ? 0 : rand.nextInt(4), rand.nextBoolean(), alpha));
        }

        if (nearBoss && worldMap != null) {
            PropPlacementHelper.placeBossDoorForeshadow(room, worldMap,
                    "/floor1/tiles_addon/tile_floor_stain_ichor.png",
                    "/floor1/tiles_addon/tile_floor_air_vent_corrupted.png",
                    null);
        }

        int northMidY = room.getPadY() + 2;
        for (int tx = floorMinX; tx <= floorMaxX; tx++) {
            if (room.getTile(tx, northMidY) == TileType.WALL && rand.nextInt(100) < (isBoss ? 18 : 6)) {
                room.setWallTileOverride(tx, northMidY, "/floor1/tiles/wall_grime.png");
            }
        }
    }
}
