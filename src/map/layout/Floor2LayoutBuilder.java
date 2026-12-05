package map.layout;

import map.Direction;
import map.Room;
import map.RoomDecal;
import map.TileType;
import map.WorldMap;
import model.pickup.AmmoPickup;
import model.prop.RoomProp;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Applies Floor 2 ("Pipe Dreams") industrial layouts, catwalk grates, steaming vents,
 * searchable crates &amp; tool chests, barrels, fences, and copper/iron wall piping.
 */
public final class Floor2LayoutBuilder {

    // K = Wooden Crate, T = Tool Chest, O = Oil Barrel, F = Chainlink Fence, A = Caution Tape Barrier, P = Pickup Anchor
    private static final String[][] SCREEN_TEMPLATES = {
            {
                    "........................",
                    "..K..F............F..K..",
                    "..O..................O..",
                    "........................",
                    "........................",
                    "..O..................O..",
                    "..K..T............T..K..",
                    "........................"
            },
            {
                    "........................",
                    "...F..F..........A..A...",
                    "...O................K...",
                    "........T......O........",
                    "........O......T........",
                    "...K................O...",
                    "...A..A..........F..F...",
                    "........................"
            },
            {
                    "........................",
                    "..O..................O..",
                    ".......F..K..K..F.......",
                    "........T......O........",
                    "........O......P........",
                    ".......A..O..O..A.......",
                    "..K..................K..",
                    "........................"
            },
            {
                    "........................",
                    "....A......K.......A....",
                    "....O......T.......O....",
                    "........................",
                    "........................",
                    "....O......T.......O....",
                    "....F......K.......F....",
                    "........................"
            },
            {
                    ".T....................K.",
                    "........................",
                    ".....A..O......O..A.....",
                    "........................",
                    "........................",
                    ".....K..F......F..K.....",
                    "........................",
                    ".P....................O."
            }
    };

    private static final String[][] SMALL_TEMPLATES = {
            {
                    ".K........O.",
                    "............",
                    "............",
                    ".O........T."
            },
            {
                    "............",
                    "..A......F..",
                    "..O......K..",
                    "............"
            },
            {
                    ".T........K.",
                    "............",
                    "............",
                    ".A...P....O."
            }
    };

    private static final String[] BOSS_ARENA = {
            "........................................",
            "..K..................................K..",
            "..O..................................O..",
            "........................................",
            ".......F.F....................F.F.......",
            ".......T........................T.......",
            "........................................",
            "........................................",
            "........................................",
            "........................................",
            "........................................",
            "........................................",
            ".......A........................A.......",
            ".......OO......................OO.......",
            "........................................",
            "..T..................................T..",
            "..K..................................K..",
            "........................................"
    };

    private Floor2LayoutBuilder() {
    }

    /** Populates Floor 2 industrial geometry, containers, catwalks, and wall piping. */
    public static List<Point> applyLayout(Room room, Random rand,
                                        AmmoPickup.Kind ammoKind, WorldMap worldMap) {
        List<Point> pickupAnchors = new ArrayList<>();
        if (room == null) {
            return pickupAnchors;
        }

        Room.RoomType type = room.getRoomType();
        paintTilesAndWalls(room, rand, worldMap);

        if (type == Room.RoomType.SPAWN) {
            addSpawnProps(room, rand, ammoKind);
            addWallDecals(room, rand);
            return pickupAnchors;
        }

        String[] pattern;
        boolean allowMirror = true;
        if (type == Room.RoomType.BOSS) {
            pattern = BOSS_ARENA;
            allowMirror = false;
        } else if (room.getRoomSize() == Room.RoomSize.SMALL) {
            pattern = SMALL_TEMPLATES[rand.nextInt(SMALL_TEMPLATES.length)];
        } else {
            pattern = SCREEN_TEMPLATES[rand.nextInt(SCREEN_TEMPLATES.length)];
        }

        PropPlacementHelper.applyPatternToRoom(room, pattern, allowMirror, rand, pickupAnchors, (ch, tx, ty) -> {
            RoomProp prop = createProp(ch, tx, ty, rand);
            if (prop != null && PropPlacementHelper.canPlaceSolidProp(room, prop)) {
                room.addProp(prop);
                if (ch == 'K' || ch == 'T') {
                    LootTable.addContainerPickup(room, prop, prop.spriteKey() + "#looted", rand, ammoKind, false);
                }
            }
        });

        addWallDecals(room, rand);
        return pickupAnchors;
    }

    private static void addSpawnProps(Room room, Random rand, AmmoPickup.Kind ammoKind) {
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int floorMinY = room.getPadY() + 4;

        RoomProp crate = new RoomProp("/floor2/props/prop_wooden_crate.png",
                (floorMinX + 2) * Room.TILE_SIZE, (floorMinY + 2) * Room.TILE_SIZE, 34, 40, true);
        if (PropPlacementHelper.canPlaceSolidProp(room, crate)) {
            room.addProp(crate);
            LootTable.addContainerPickup(room, crate, crate.spriteKey() + "#looted", rand, ammoKind, false);
        }

        RoomProp barrel = new RoomProp("/floor2/props/prop_oil_barrel_intact.png",
                (floorMaxX - 3) * Room.TILE_SIZE, (floorMinY + 2) * Room.TILE_SIZE, 26, 42, true);
        if (PropPlacementHelper.canPlaceSolidProp(room, barrel)) {
            room.addProp(barrel);
        }
    }

    private static RoomProp createProp(char token, int tx, int ty, Random rand) {
        int px = tx * Room.TILE_SIZE;
        int py = ty * Room.TILE_SIZE;
        return switch (token) {
            case 'K' -> new RoomProp("/floor2/props/prop_wooden_crate.png", px - 1, py - 8, 34, 40, true);
            case 'T' -> new RoomProp("/floor2/props/prop_tool_chest.png", px - 3, py - 7, 38, 39, true);
            case 'O' -> rand.nextBoolean()
                    ? new RoomProp("/floor2/props/prop_oil_barrel_intact.png", px + 3, py - 10, 26, 42, true)
                    : new RoomProp("/floor2/props/prop_oil_barrel_dented.png", px, py - 10, 32, 42, true);
            case 'F' -> new RoomProp("/floor2/props/prop_chainlink_fence.png", px - 10, py - 14, 52, 46, true);
            case 'A' -> new RoomProp("/floor2/props/prop_caution_tape_barrier.png", px - 8, py - 4, 48, 36, true);
            default -> null;
        };
    }

    private static void paintTilesAndWalls(Room room, Random rand, WorldMap worldMap) {
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int floorMinY = room.getPadY() + 4;
        int floorMaxY = room.getHeight() - room.getPadY() - 3;
        boolean isBoss = room.getRoomType() == Room.RoomType.BOSS;
        boolean nearBoss = worldMap != null && worldMap.isConnectedToBoss(room);

        if (isBoss) {
            int ringMinX = floorMinX + 1;
            int ringMaxX = floorMaxX - 1;
            int ringMinY = floorMinY + 1;
            int ringMaxY = floorMaxY - 1;
            for (int tx = ringMinX; tx <= ringMaxX; tx++) {
                room.setFloorTileOverride(tx, ringMinY, "/floor2/tiles/tile_metal_catwalk_grate.png");
                room.setFloorTileOverride(tx, ringMaxY, "/floor2/tiles/tile_metal_catwalk_grate.png");
            }
            for (int ty = ringMinY; ty <= ringMaxY; ty++) {
                room.setFloorTileOverride(ringMinX, ty, "/floor2/tiles/tile_metal_catwalk_grate.png");
                room.setFloorTileOverride(ringMaxX, ty, "/floor2/tiles/tile_metal_catwalk_grate.png");
            }
        } else {
            if (room.hasDoor(Direction.NORTH) && room.hasDoor(Direction.SOUTH)) {
                int midX = (room.getDoorOffset(Direction.NORTH) + room.getDoorOffset(Direction.SOUTH)) / 2;
                midX = Math.max(floorMinX + 1, Math.min(floorMaxX - 1, midX));
                for (int ty = floorMinY; ty <= floorMaxY; ty++) {
                    room.setFloorTileOverride(midX, ty, "/floor2/tiles/tile_metal_catwalk_grate.png");
                    room.setFloorTileOverride(midX - 1, ty, "/floor2/tiles/tile_metal_catwalk_grate.png");
                }
            } else if (room.hasDoor(Direction.WEST) && room.hasDoor(Direction.EAST)) {
                int midY = (room.getDoorOffset(Direction.WEST) + room.getDoorOffset(Direction.EAST)) / 2;
                midY = Math.max(floorMinY + 1, Math.min(floorMaxY - 1, midY));
                for (int tx = floorMinX; tx <= floorMaxX; tx++) {
                    room.setFloorTileOverride(tx, midY, "/floor2/tiles/tile_metal_catwalk_grate.png");
                    room.setFloorTileOverride(tx, midY - 1, "/floor2/tiles/tile_metal_catwalk_grate.png");
                }
            } else if (rand.nextBoolean()) {
                int midY = (floorMinY + floorMaxY) / 2;
                for (int tx = floorMinX + 1; tx <= floorMaxX - 1; tx++) {
                    room.setFloorTileOverride(tx, midY, "/floor2/tiles/tile_metal_catwalk_grate.png");
                }
            }
        }

        int ventCount = isBoss ? 6 : (room.getRoomSize() == Room.RoomSize.BIG ? 5 : 3);
        for (int i = 0; i < ventCount; i++) {
            int tx = floorMinX + 1 + rand.nextInt(Math.max(1, floorMaxX - floorMinX - 1));
            int ty = floorMinY + 1 + rand.nextInt(Math.max(1, floorMaxY - floorMinY - 1));
            if (room.getTile(tx, ty) == TileType.FLOOR && room.getFloorTileOverride(tx, ty) == null) {
                String vent = rand.nextInt(10) < 6
                        ? "/floor2/tiles/tile_steam_vent.gif"
                        : "/floor2/tiles/tile_steam_vent_idle.png";
                room.setFloorTileOverride(tx, ty, vent);
            }
        }

        String[] concreteAccents = {
                "/floor2/tiles/tile_concrete_cracked_b.png",
                "/floor2/tiles/tile_floor_rust_stained.png",
                "/floor2/tiles/tile_floor_oil_slick.png"
        };
        int accentCount = room.getRoomSize() == Room.RoomSize.BIG ? 24 : 14;
        for (int i = 0; i < accentCount; i++) {
            int tx = floorMinX + rand.nextInt(Math.max(1, floorMaxX - floorMinX + 1));
            int ty = floorMinY + rand.nextInt(Math.max(1, floorMaxY - floorMinY + 1));
            if (room.getTile(tx, ty) == TileType.FLOOR && room.getFloorTileOverride(tx, ty) == null) {
                room.setFloorTileOverride(tx, ty, concreteAccents[rand.nextInt(concreteAccents.length)]);
            }
        }

        if (nearBoss && worldMap != null) {
            PropPlacementHelper.placeBossDoorForeshadow(room, worldMap,
                    "/floor2/tiles/tile_floor_oil_slick.png",
                    "/floor2/tiles/tile_steam_vent.gif",
                    null);
        }

        int northTopY = room.getPadY() + 1;
        int northMidY = room.getPadY() + 2;
        int northBotY = room.getPadY() + 3;
        int brickBayStart = floorMinX + 2 + rand.nextInt(Math.max(1, (floorMaxX - floorMinX) / 2));
        int brickBayLen = 4 + rand.nextInt(4);

        for (int tx = floorMinX; tx <= floorMaxX; tx++) {
            if (room.getTile(tx, northTopY) == TileType.WALL && rand.nextInt(10) < 4) {
                room.setWallTileOverride(tx, northTopY, "/floor2/tiles/wall_top_rim_b.png");
            }
            if (room.getTile(tx, northMidY) == TileType.WALL) {
                if (tx >= brickBayStart && tx < brickBayStart + brickBayLen) {
                    room.setWallTileOverride(tx, northMidY, "/floor2/tiles/wall_baseboard_b.png");
                } else if (rand.nextInt(10) < 3) {
                    room.setWallTileOverride(tx, northMidY, "/floor2/tiles/wall_concrete_cracked.png");
                }
            }
            if (room.getTile(tx, northBotY) == TileType.WALL && rand.nextInt(10) < 2) {
                room.setWallTileOverride(tx, northBotY, "/floor2/tiles/wall_concrete_cracked.png");
            }
        }

        int pipeRuns = room.getRoomSize() == Room.RoomSize.BIG ? 5 : 3;
        int span = Math.max(1, floorMaxX - floorMinX + 1);
        for (int run = 0; run < pipeRuns; run++) {
            int startX = floorMinX + 1 + rand.nextInt(Math.max(1, span - 3));
            boolean copperClean = rand.nextBoolean();
            int len = copperClean ? 1 : (2 + rand.nextInt(3));
            for (int dx = 0; dx < len && startX + dx <= floorMaxX; dx++) {
                int tx = startX + dx;
                if (room.getTile(tx, northBotY) != TileType.WALL) {
                    break;
                }
                room.setWallTileOverride(tx, northBotY, copperClean
                        ? "/floor2/tiles/wall_pipe_copper.png"
                        : "/floor2/tiles/wall_bottom_rim.png");
            }
        }
    }

    private static void addWallDecals(Room room, Random rand) {
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int ts = Room.TILE_SIZE;
        int northTopY = (room.getPadY() + 1) * ts;
        int northMidY = (room.getPadY() + 2) * ts;
        int northBotY = (room.getPadY() + 3) * ts;
        boolean big = room.getRoomSize() == Room.RoomSize.BIG;

        String[] wallSpecs = {
                "/floor2/props/prop_pipe_bundle_vertical.png",
                "/floor2/props/prop_pressure_gauge_panel.png",
                "/floor2/props/prop_electrical_junction_box.png",
                "/floor2/props/prop_red_valve_wheel.png",
                "/floor2/props/prop_leaking_pipe.gif",
                "/floor2/props/prop_hanging_chains.png"
        };

        int decalAttempts = big ? 10 : 6;
        for (int i = 0; i < decalAttempts; i++) {
            int tx = floorMinX + 1 + rand.nextInt(Math.max(1, floorMaxX - floorMinX - 2));
            String sprite = wallSpecs[i < wallSpecs.length ? i : rand.nextInt(wallSpecs.length)];
            RoomDecal decal;
            if (sprite.contains("pipe_bundle_vertical")) {
                decal = new RoomDecal(sprite, tx * ts, northTopY + 12, 34, 52);
            } else if (sprite.contains("pressure_gauge")) {
                decal = new RoomDecal(sprite, tx * ts + 1, northMidY, 30, 31);
            } else if (sprite.contains("junction_box")) {
                decal = new RoomDecal(sprite, tx * ts + 3, northMidY, 26, 32);
            } else if (sprite.contains("red_valve")) {
                decal = new RoomDecal(sprite, tx * ts - 4, northBotY + 4, 42, 23);
            } else if (sprite.contains("leaking_pipe")) {
                decal = new RoomDecal(sprite, tx * ts - 6, northBotY - 8, 44, 36);
            } else {
                decal = new RoomDecal(sprite, tx * ts + 3, northTopY + 2, 26, 38);
            }
            if (PropPlacementHelper.canPlaceWallDecal(room, decal)) {
                room.addWallDecal(decal);
            }
        }
    }
}
