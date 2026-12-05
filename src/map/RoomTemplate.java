package map;

import model.floor.experiment.ExitTerminal;
import model.floor.experiment.SpecimenContainer;
import model.floor.experiment.SpecimenType;
import screens.lighting.LightSource;
import java.awt.Color;
import model.pickup.AmmoPickup;
import model.pickup.BandagePickup;
import model.pickup.ContainerPickup;
import model.pickup.KevlarArmorPickup;
import model.pickup.LiquidPain;
import model.pickup.NotePickup;
import model.pickup.Pickup;
import model.pickup.WeaponPickup;
import model.prop.RoomProp;
import model.weapon.AlmondWater;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Premade tactical room templates and environmental dressing for all three floors:
 * <ul>
 *   <li>Floor 1 ({@link FloorTheme#LEVEL_0_LOBBY} — "The Lobby"): 2.5D structural interior pillars,
 *       damp carpet stains, air vents, ceiling leaks, and weathered yellow wallpaper.</li>
 *   <li>Floor 2 ({@link FloorTheme#LEVEL_2_PIPEDREAM} — "Pipe Dreams"): metal catwalk walkways,
 *       steaming floor vents, searchable crates &amp; tool chests, barrels, chainlink fences,
 *       caution barriers, copper/iron wall pipe runs, gauges, valves, and leaking pipes.</li>
 *   <li>Floor 3 ({@link FloorTheme#LEVEL_3_OFFICE} — "The Office"): linoleum hallways paired with
 *       carpeted workstation islands, front/rear desks, chairs, PCs, copiers, vending machines,
 *       water coolers, frosted windows, fire alarms, hanging wires, and surreal Backrooms anomalies.</li>
 * </ul>
 */
public final class RoomTemplate {

    // =========================================================================
    // Floor 2 ("Pipe Dreams") Templates
    // K = Wooden Crate (container), T = Tool Chest (container), O = Oil Barrel,
    // F = Chainlink Fence, A = Caution Tape Barrier, P = Pickup Anchor
    // =========================================================================
    private static final String[][] FLOOR2_SCREEN_TEMPLATES = {
            // 0: Maintenance Catwalk — four industrial cover pods framing wide crosslanes
            {
                    "........................",
                    "..K..F............F..K..",
                    "........................",
                    "........................",
                    "........................",
                    "..O..................O..",
                    "..K..T............T..K..",
                    "........................"
            },
            // 1: Fenced Utility Bay — staggered chainlink fences and caution barriers
            {
                    "........................",
                    "...F..F..........A..A...",
                    "....................K...",
                    "........T......O........",
                    "........O......T........",
                    "...K....................",
                    "...A..A..........F..F...",
                    "........................"
            },
            // 2: Boiler Storage — central industrial supply hub
            {
                    "........................",
                    "........................",
                    ".......F..K..K..F.......",
                    "........T......O........",
                    "........O......P........",
                    ".......A..O..O..A.......",
                    "..K..................K..",
                    "........................"
            },
            // 3: Pipe Trench — twin flank barricades with corner storage
            {
                    "........................",
                    "....A......K.......A....",
                    "...........T............",
                    "........................",
                    "........................",
                    "....O......T.......O....",
                    "....F......K.......F....",
                    "........................"
            },
            // 4: Hazard Checkpoint — wide arena with staggered barrels & crates
            {
                    ".T....................K.",
                    "........................",
                    ".....A............A.....",
                    "........................",
                    "........................",
                    ".....K..F......F..K.....",
                    "........................",
                    ".P....................O."
            }
    };

    private static final String[][] FLOOR2_SMALL_TEMPLATES = {
            // 0: Crate & Barrel Corners
            {
                    ".K..........",
                    "............",
                    "............",
                    ".O........T."
            },
            // 1: Industrial Barricade
            {
                    "............",
                    "..A......F..",
                    ".........K..",
                    "............"
            },
            // 2: Utility Locker
            {
                    ".T........K.",
                    "............",
                    "............",
                    ".A...P......"
            }
    };

    private static final String[][] FLOOR2_BIG_TEMPLATES = {
            // 0: Twin Maintenance Bays — four corner storage pods with dual flanking barriers
            {
                    "........................................",
                    "..K...O..........................O...K..",
                    "......F..........................F......",
                    "........................................",
                    ".........T....A..........A....T.........",
                    "..............O..........O..............",
                    "........................................",
                    "......FF........................FF......",
                    "........................................",
                    "............P............P..............",
                    "......AA........................AA......",
                    "........................................",
                    "..............O..........O..............",
                    ".........K....F..........F....K.........",
                    "........................................",
                    "......A..........................A......",
                    "..T...O..........................O...T..",
                    "........................................"
            },
            // 1: Pipeworks Crossroads — four quadrant islands framing wide combat lanes
            {
                    "........................................",
                    "...F..F..........................A..A...",
                    "...K................................T...",
                    "........................................",
                    "..........K..T............O..F..........",
                    "..........O..................K..........",
                    "........................................",
                    "......A..........................F......",
                    "..............P.........................",
                    ".........................P..............",
                    "......F..........................A......",
                    "........................................",
                    "..........O..................T..........",
                    "..........F..O............K..A..........",
                    "........................................",
                    "...T................................K...",
                    "...A..A..........................F..F...",
                    "........................................"
            },
            // 2: Storage Foundry — staggered industrial racks, crates, and caution chokepoints
            {
                    "........................................",
                    "..T..................................K..",
                    ".......A..F................F..A.........",
                    "........................................",
                    ".....K..........O....O..........T.......",
                    "........................................",
                    "..........F..K..........T..F............",
                    "........................................",
                    "........................................",
                    ".......O............P.............O.....",
                    "........................................",
                    "..........A..T..........K..A............",
                    "........................................",
                    ".....O..........F....F..........O.......",
                    "........................................",
                    ".......F..A................A..F.........",
                    "..K..................................T..",
                    "........................................"
            }
    };

    private static final String[] BOSS_PIPEDREAM_ARENA = {
            "........................................",
            "..K..................................K..",
            "..O..................................O..",
            "........................................",
            ".......FF......................FF.......",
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

    // =========================================================================
    // Floor 3 ("The Office") Templates
    // D = Desk front (container), R = Desk rear (container), C = Filing cabinet (container),
    // H / V = Cubicle partitions, B = Stacked boxes, S = Single box,
    // X = Office printer/copier, W = Water cooler, K = Knocked cooler,
    // M = Vending machine, G = Trash can, P = Pickup Anchor
    // =========================================================================
    private static final String[][] FLOOR3_SCREEN_TEMPLATES = {
            // 0: Four-Corner Cubicles — classic 4-quadrant workstations with opposing desks
            {
                    "........................",
                    ".H..D..............D..H.",
                    ".V....................V.",
                    ".......C........C.......",
                    ".......G........S.......",
                    ".V....................V.",
                    ".H..D..............D..H.",
                    "........................"
            },
            // 1: Staggered Office Lanes — cubicle rows, copier hub, and archive boxes
            {
                    "........................",
                    "...H..H..........D..C...",
                    "........................",
                    "........X......C........",
                    "........C......B........",
                    "........................",
                    "...D..G..........H..H...",
                    "........................"
            },
            // 2: Central Workstation Island — loop around the center desk/copier hub
            {
                    "........................",
                    "..B..................S..",
                    "......H..H....H..H......",
                    ".......D........X.......",
                    ".......C........P.......",
                    "......H..H....H..H......",
                    "..G..................C..",
                    "........................"
            },
            // 3: Filing Maze — vertical partitions & filing cabinets for peek-shooting
            {
                    "........................",
                    "....V......C.......V....",
                    "....V......D.......V....",
                    "........................",
                    "........................",
                    "....V......D.......V....",
                    "....V......C.......V....",
                    "........................"
            },
            // 4: Break Lounge — perimeter vending/cooler, copier, and scattered boxes
            {
                    ".W....................M.",
                    "........................",
                    "......B..........X......",
                    "........................",
                    "........................",
                    "......D..........D......",
                    "........................",
                    ".G.........P..........S."
            }
    };

    private static final String[][] FLOOR3_SMALL_TEMPLATES = {
            // 0: Corner Archive Pods
            {
                    ".C........C.",
                    "............",
                    "............",
                    ".B........S."
            },
            // 1: Copy Alcove
            {
                    "............",
                    "..D......X..",
                    "..G......C..",
                    "............"
            },
            // 2: Side Cubicles
            {
                    "..V......V..",
                    "..H......H..",
                    "............",
                    ".W...P....G."
            }
    };

    private RoomTemplate() {}

    // =========================================================================
    // FLOOR 1: LEVEL_0_LOBBY ("The Lobby")
    // =========================================================================

    /**
     * Applies Floor 1 ("The Lobby") liminal architecture: 2.5D structural interior pillars,
     * floor drains &amp; expansion seams, damp carpet decals, and weathered yellow wallpaper.
     */
    public static void applyFloor1Layout(Room room, Random rand, WorldMap worldMap) {
        if (room == null) {
            return;
        }

        Room.RoomType type = room.getRoomType();
        if (type == Room.RoomType.SPAWN) {
            decorateFloor1Room(room, rand, worldMap, true);
            return;
        }

        if (type == Room.RoomType.BOSS) {
            placeFloor1BossPillars(room, rand);
        } else {
            placeFloor1NormalPillars(room, rand);
        }

        decorateFloor1Room(room, rand, worldMap, false);
    }

    private static void placeFloor1BossPillars(Room room, Random rand) {
        int innerMinX = room.getPadX() + 4;
        int innerMaxX = room.getWidth() - room.getPadX() - 5;
        int innerMinY = room.getPadY() + 6;
        int innerMaxY = room.getHeight() - room.getPadY() - 5;

        // 4 spacious corner 3x2 yellow-wallpaper columns framing the Boss arena
        int offsetX = 5;
        int offsetY = 2;
        placeInteriorWallBlock(room, innerMinX + offsetX, innerMinY + offsetY, 3, 2, 4, rand, true);
        placeInteriorWallBlock(room, innerMaxX - offsetX - 2, innerMinY + offsetY, 3, 2, 4, rand, true);
        placeInteriorWallBlock(room, innerMinX + offsetX, innerMaxY - offsetY - 1, 3, 2, 4, rand, true);
        placeInteriorWallBlock(room, innerMaxX - offsetX - 2, innerMaxY - offsetY - 1, 3, 2, 4, rand, true);
    }

    private static void placeFloor1NormalPillars(Room room, Random rand) {
        int innerMinX = room.getPadX() + 4;
        int innerMaxX = room.getWidth() - room.getPadX() - 5;
        int innerMinY = room.getPadY() + 6;
        int innerMaxY = room.getHeight() - room.getPadY() - 5;
        int availW = innerMaxX - innerMinX + 1;
        int availH = innerMaxY - innerMinY + 1;

        if (room.getRoomSize() == Room.RoomSize.SMALL) {
            // Max 1 pillar on SMALL rooms
            int variant = rand.nextInt(3);
            if (variant == 0) {
                placeInteriorWallBlock(room, innerMinX + 1, innerMinY + 1, 2, 2, 2, rand, true);
            } else if (variant == 1) {
                placeInteriorWallBlock(room, innerMaxX - 2, innerMinY + 1, 2, 2, 2, rand, true);
            } else {
                int x = rand.nextBoolean() ? innerMinX + 1 : innerMaxX - 3;
                placeInteriorWallBlock(room, x, innerMinY + 1, 3, 2, 2, rand, true);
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
                // 4-column grand lobby hall
                placeInteriorWallBlock(room, qx1, qy1, 3, 2, 3, rand, true);
                placeInteriorWallBlock(room, qx3, qy1, 3, 2, 3, rand, true);
                placeInteriorWallBlock(room, qx1, qy2, 3, 2, 3, rand, true);
                placeInteriorWallBlock(room, qx3, qy2, 3, 2, 3, rand, true);
            } else if (variant == 1) {
                // 3 long liminal partition walls
                placeInteriorWallBlock(room, qx1, qy1 + 1, 5, 2, 3, rand, true);
                placeInteriorWallBlock(room, qx3 - 2, qy1 + 1, 5, 2, 3, rand, true);
                placeInteriorWallBlock(room, innerMinX + availW / 2 - 3, qy2 - 1, 6, 2, 3, rand, true);
            } else {
                // 4 staggered alcoves
                placeInteriorWallBlock(room, qx1 + 1, qy1, 3, 3, 3, rand, true);
                placeInteriorWallBlock(room, qx3 - 1, qy1, 3, 3, 3, rand, true);
                placeInteriorWallBlock(room, qx1 + 1, qy2 - 1, 3, 3, 3, rand, true);
                placeInteriorWallBlock(room, qx3 - 1, qy2 - 1, 3, 3, 3, rand, true);
            }
            return;
        }

        // SCREEN room (24 x 8 safe interior) — max 3 pillars
        int variant = rand.nextInt(5);
        switch (variant) {
            case 0 -> {
                // Twin Columns — two symmetrical 2x2 yellow columns
                placeInteriorWallBlock(room, innerMinX + 4, innerMinY + 3, 2, 2, 2, rand, true);
                placeInteriorWallBlock(room, innerMaxX - 5, innerMinY + 3, 2, 2, 2, rand, true);
            }
            case 1 -> {
                // Staggered Drywall Partitions — two offset 4x2 liminal dividers
                boolean flip = rand.nextBoolean();
                int topX = flip ? innerMinX + 3 : innerMaxX - 6;
                int botX = flip ? innerMaxX - 6 : innerMinX + 3;
                placeInteriorWallBlock(room, topX, innerMinY + 1, 4, 2, 2, rand, true);
                placeInteriorWallBlock(room, botX, innerMaxY - 2, 4, 2, 2, rand, true);
            }
            case 2 -> {
                // Three-Column Triangle — 3 balanced columns with open center crosslanes
                boolean flip = rand.nextBoolean();
                int pairY = flip ? innerMinY + 1 : innerMaxY - 2;
                int singleY = flip ? innerMaxY - 2 : innerMinY + 1;
                placeInteriorWallBlock(room, innerMinX + 3, pairY, 2, 2, 2, rand, true);
                placeInteriorWallBlock(room, innerMaxX - 4, pairY, 2, 2, 2, rand, true);
                placeInteriorWallBlock(room, innerMinX + availW / 2 - 1, singleY, 2, 2, 2, rand, true);
            }
            case 3 -> {
                // Split Lobby Alcoves — two flanking 3x2 partitions + 1 offset column
                placeInteriorWallBlock(room, innerMinX + 2, innerMinY + 3, 3, 2, 2, rand, true);
                placeInteriorWallBlock(room, innerMaxX - 4, innerMinY + 3, 3, 2, 2, rand, true);
                int colX = rand.nextBoolean() ? innerMinX + 8 : innerMaxX - 9;
                placeInteriorWallBlock(room, colX, innerMinY, 2, 2, 2, rand, true);
            }
            default -> {
                // Asymmetric Pillar Trio — eerie off-balance Backrooms geometry
                placeInteriorWallBlock(room, innerMinX + 3, innerMinY + 1, 3, 2, 2, rand, true);
                placeInteriorWallBlock(room, innerMaxX - 4, innerMinY + 2, 2, 3, 2, rand, true);
                placeInteriorWallBlock(room, innerMinX + 7, innerMaxY - 2, 2, 2, 2, rand, true);
            }
        }
    }

    /**
     * Places a rectangular 2.5D interior structural wall block if every tile is inside the
     * walkable safe interior, clear of center spawn, and separated by at least 1 tile from
     * other interior walls so rooms never develop dead-end traps.
     */
    private static void placeInteriorWallBlock(Room room, int startTx, int startTy,
                                               int blockW, int blockH, int centerRadius,
                                               Random rand, boolean floor1Wallpaper) {
        if (blockW < 2 || blockH < 2) {
            return;
        }
        // Validate block footprint + 1-tile safety margin against existing walls
        for (int tx = startTx - 1; tx <= startTx + blockW; tx++) {
            for (int ty = startTy - 1; ty <= startTy + blockH; ty++) {
                boolean insideBlock = tx >= startTx && tx < startTx + blockW
                        && ty >= startTy && ty < startTy + blockH;
                if (insideBlock) {
                    if (room.isInDoorCorridor(tx, ty) || room.isCenterSafeZone(tx, ty, centerRadius)) {
                        return;
                    }
                    if (room.getTile(tx, ty) != TileType.FLOOR) {
                        return;
                    }
                } else {
                    // Require at least 1 tile of walkable floor around every pillar block
                    if (room.getTile(tx, ty) == TileType.WALL) {
                        return;
                    }
                }
            }
        }

        room.addPillarCenter((2 * startTx + blockW) * Room.TILE_SIZE / 2,
                (2 * startTy + blockH) * Room.TILE_SIZE / 2);

        String[] pillarBottomVariants = {
                "/floors/floor1/tiles_addon/wall_wallpaper_torn_a.png",
                "/floors/floor1/tiles_addon/wall_wallpaper_torn_b.png",
                "/floors/floor1/tiles_addon/wall_wallpaper_water_stain.png"
        };

        for (int tx = startTx; tx < startTx + blockW; tx++) {
            for (int ty = startTy; ty < startTy + blockH; ty++) {
                room.setTile(tx, ty, TileType.WALL);
                if (floor1Wallpaper) {
                    if (ty == startTy + blockH - 1 && rand.nextInt(10) < 3) {
                        room.setWallTileOverride(tx, ty,
                                pillarBottomVariants[rand.nextInt(pillarBottomVariants.length)]);
                    } else if (blockH >= 3 && ty == startTy + 1 && rand.nextInt(10) < 4) {
                        room.setWallTileOverride(tx, ty, "/floors/floor1/tiles/wall_grime.png");
                    }
                }
            }
        }
    }

    private static void decorateFloor1Room(Room room, Random rand, WorldMap worldMap, boolean isSpawn) {
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int floorMinY = room.getPadY() + 4;
        int floorMaxY = room.getHeight() - room.getPadY() - 3;
        int ts = Room.TILE_SIZE;
        boolean isBoss = room.getRoomType() == Room.RoomType.BOSS;
        boolean nearBoss = worldMap != null && worldMap.isConnectedToBoss(room);

        // 1. Subtle architectural floor tile overrides (expansion seam strip + floor drains + worn tiles)
        if (!isSpawn && rand.nextInt(10) < 6) {
            int seamX = floorMinX + 2 + rand.nextInt(Math.max(1, floorMaxX - floorMinX - 3));
            for (int ty = floorMinY; ty <= floorMaxY; ty++) {
                if (room.getTile(seamX, ty) == TileType.FLOOR) {
                    room.setFloorTileOverride(seamX, ty, "/floors/floor1/tiles/tile_floor_expansion_joint.png");
                }
            }
        }

        int floorVariantCount = room.getRoomSize() == Room.RoomSize.BIG ? 16 : (isSpawn ? 4 : 9);
        String[] floorTileVariants = {
                "/floors/floor1/tiles/tile_floor_cracked.png",
                "/floors/floor1/tiles/tile_floor_stained.png",
                "/floors/floor1/tiles/tile_floor_drain_grate.png"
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

        // 2. Floor decals (damp carpet, leak puddles, air vents, mold/burn/ichor stains, scuff marks)
        String[] normalDecals = {
                "/floors/floor1/tiles_addon/tile_floor_damp_carpet.png",
                "/floors/floor1/tiles_addon/tile_floor_ceiling_leak_puddle.png",
                "/floors/floor1/tiles_addon/tile_floor_scuff_marks.png",
                "/floors/floor1/tiles_addon/tile_floor_air_vent_clean.png",
                "/floors/floor1/tiles_addon/tile_floor_stain_mold.png",
                "/floors/floor1/tiles_addon/tile_floor_stain_burn.png"
        };
        String[] eerieDecals = {
                "/floors/floor1/tiles_addon/tile_floor_air_vent_corrupted.png",
                "/floors/floor1/tiles_addon/tile_floor_stain_ichor.png",
                "/floors/floor1/tiles_addon/tile_floor_stain_mold.png",
                "/floors/floor1/tiles_addon/tile_floor_ceiling_leak_puddle.png"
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

        // Boss-approach visual foreshadowing on Floor 1: ichor & corrupted vent near boss door
        if (nearBoss && worldMap != null) {
            placeBossDoorForeshadow(room, worldMap, "/floors/floor1/tiles_addon/tile_floor_stain_ichor.png",
                    "/floors/floor1/tiles_addon/tile_floor_air_vent_corrupted.png", null);
        }

        // 3. North-wall weathered wallpaper overrides (grime only on row 2; torn/stain kept on interior pillars)
        int northMidY = room.getPadY() + 2;
        for (int tx = floorMinX; tx <= floorMaxX; tx++) {
            if (room.getTile(tx, northMidY) == TileType.WALL && rand.nextInt(100) < (isBoss ? 18 : 6)) {
                room.setWallTileOverride(tx, northMidY, "/floors/floor1/tiles/wall_grime.png");
            }
        }
    }

    // =========================================================================
    // FLOOR 2: LEVEL_2_PIPEDREAM ("Pipe Dreams")
    // =========================================================================

    /**
     * Applies Floor 2 ("Pipe Dreams") industrial layouts, catwalk grates, steaming vents,
     * searchable crates &amp; tool chests, barrels, fences, and copper/iron wall piping.
     */
    public static List<Point> applyFloor2Layout(Room room, Random rand,
                                                AmmoPickup.Kind ammoKind, WorldMap worldMap) {
        List<Point> pickupAnchors = new ArrayList<>();
        if (room == null) {
            return pickupAnchors;
        }

        Room.RoomType type = room.getRoomType();
        paintFloor2TilesAndWalls(room, rand, worldMap);

        if (type == Room.RoomType.SPAWN) {
            addFloor2SpawnProps(room, rand, ammoKind, worldMap);
            addFloor2WallDecals(room, rand);
            return pickupAnchors;
        }

        String[] pattern;
        boolean allowMirror = true;
        if (type == Room.RoomType.BOSS) {
            pattern = BOSS_PIPEDREAM_ARENA;
            allowMirror = false;
        } else if (room.getRoomSize() == Room.RoomSize.SMALL) {
            pattern = FLOOR2_SMALL_TEMPLATES[rand.nextInt(FLOOR2_SMALL_TEMPLATES.length)];
        } else if (room.getRoomSize() == Room.RoomSize.BIG) {
            pattern = FLOOR2_BIG_TEMPLATES[rand.nextInt(FLOOR2_BIG_TEMPLATES.length)];
        } else {
            pattern = FLOOR2_SCREEN_TEMPLATES[rand.nextInt(FLOOR2_SCREEN_TEMPLATES.length)];
        }

        applyPatternToRoom(room, pattern, allowMirror, rand, pickupAnchors, (ch, tx, ty) -> {
            RoomProp prop = createFloor2Prop(ch, tx, ty, rand);
            if (prop != null && canPlaceSolidProp(room, prop)) {
                room.addProp(prop);
                if (ch == 'K' || ch == 'T') {
                    String openSprite = prop.spriteKey().replace(".png", "_open.png");
                    addContainerPickup(room, prop, openSprite, rand, ammoKind, worldMap);
                }
            }
        });

        addFloor2WallDecals(room, rand);
        return pickupAnchors;
    }

    private static void addFloor2SpawnProps(Room room, Random rand, AmmoPickup.Kind ammoKind, WorldMap worldMap) {
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int floorMinY = room.getPadY() + 4;

        RoomProp crate = new RoomProp("/floors/floor2/props/prop_wooden_crate.png",
                (floorMinX + 2) * Room.TILE_SIZE, (floorMinY + 2) * Room.TILE_SIZE, 34, 40, true);
        if (canPlaceSolidProp(room, crate)) {
            room.addProp(crate);
            String openSprite = crate.spriteKey().replace(".png", "_open.png");
            addContainerPickup(room, crate, openSprite, rand, ammoKind, worldMap);
        }

        RoomProp barrel = new RoomProp("/floors/floor2/props/prop_oil_barrel_intact.png",
                (floorMaxX - 3) * Room.TILE_SIZE, (floorMinY + 2) * Room.TILE_SIZE, 26, 42, true);
        if (canPlaceSolidProp(room, barrel)) {
            room.addProp(barrel);
        }
    }

    private static RoomProp createFloor2Prop(char token, int tx, int ty, Random rand) {
        int px = tx * Room.TILE_SIZE;
        int py = ty * Room.TILE_SIZE;
        return switch (token) {
            case 'K' -> new RoomProp("/floors/floor2/props/prop_wooden_crate.png", px - 1, py - 8, 34, 40, true);
            case 'T' -> new RoomProp("/floors/floor2/props/prop_tool_chest.png", px - 3, py - 7, 38, 39, true);
            case 'O' -> rand.nextBoolean()
                    ? new RoomProp("/floors/floor2/props/prop_oil_barrel_intact.png", px + 3, py - 10, 26, 42, true)
                    : new RoomProp("/floors/floor2/props/prop_oil_barrel_dented.png", px, py - 10, 32, 42, true);
            case 'F' -> new RoomProp("/floors/floor2/props/prop_chainlink_fence.png", px - 10, py - 14, 52, 46, true);
            case 'A' -> new RoomProp("/floors/floor2/props/prop_caution_tape_barrier.png", px - 8, py - 4, 48, 36, true);
            default -> null;
        };
    }

    private static void paintFloor2TilesAndWalls(Room room, Random rand, WorldMap worldMap) {
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int floorMinY = room.getPadY() + 4;
        int floorMaxY = room.getHeight() - room.getPadY() - 3;
        boolean isBoss = room.getRoomType() == Room.RoomType.BOSS;
        boolean nearBoss = worldMap != null && worldMap.isConnectedToBoss(room);

        // 1. Intentional metal catwalk walkways
        if (isBoss) {
            // Perimeter catwalk ring around Boss arena
            int ringMinX = floorMinX + 1;
            int ringMaxX = floorMaxX - 1;
            int ringMinY = floorMinY + 1;
            int ringMaxY = floorMaxY - 1;
            for (int tx = ringMinX; tx <= ringMaxX; tx++) {
                room.setFloorTileOverride(tx, ringMinY, "/floors/floor2/tiles/tile_metal_catwalk_grate.png");
                room.setFloorTileOverride(tx, ringMaxY, "/floors/floor2/tiles/tile_metal_catwalk_grate.png");
            }
            for (int ty = ringMinY; ty <= ringMaxY; ty++) {
                room.setFloorTileOverride(ringMinX, ty, "/floors/floor2/tiles/tile_metal_catwalk_grate.png");
                room.setFloorTileOverride(ringMaxX, ty, "/floors/floor2/tiles/tile_metal_catwalk_grate.png");
            }
        } else {
            // Connect opposite doors or run a central maintenance catwalk strip
            if (room.hasDoor(Direction.NORTH) && room.hasDoor(Direction.SOUTH)) {
                int midX = (room.getDoorOffset(Direction.NORTH) + room.getDoorOffset(Direction.SOUTH)) / 2;
                midX = Math.max(floorMinX + 1, Math.min(floorMaxX - 1, midX));
                for (int ty = floorMinY; ty <= floorMaxY; ty++) {
                    room.setFloorTileOverride(midX, ty, "/floors/floor2/tiles/tile_metal_catwalk_grate.png");
                    room.setFloorTileOverride(midX - 1, ty, "/floors/floor2/tiles/tile_metal_catwalk_grate.png");
                }
            } else if (room.hasDoor(Direction.WEST) && room.hasDoor(Direction.EAST)) {
                int midY = (room.getDoorOffset(Direction.WEST) + room.getDoorOffset(Direction.EAST)) / 2;
                midY = Math.max(floorMinY + 1, Math.min(floorMaxY - 1, midY));
                for (int tx = floorMinX; tx <= floorMaxX; tx++) {
                    room.setFloorTileOverride(tx, midY, "/floors/floor2/tiles/tile_metal_catwalk_grate.png");
                    room.setFloorTileOverride(tx, midY - 1, "/floors/floor2/tiles/tile_metal_catwalk_grate.png");
                }
            } else if (rand.nextBoolean()) {
                int midY = (floorMinY + floorMaxY) / 2;
                for (int tx = floorMinX + 1; tx <= floorMaxX - 1; tx++) {
                    room.setFloorTileOverride(tx, midY, "/floors/floor2/tiles/tile_metal_catwalk_grate.png");
                }
            }
        }

        // 2. Animated & idle floor steam vents + cracked concrete, rust stains, oil slicks
        int ventCount = isBoss ? 6 : (room.getRoomSize() == Room.RoomSize.BIG ? 5 : 3);
        for (int i = 0; i < ventCount; i++) {
            int tx = floorMinX + 1 + rand.nextInt(Math.max(1, floorMaxX - floorMinX - 1));
            int ty = floorMinY + 1 + rand.nextInt(Math.max(1, floorMaxY - floorMinY - 1));
            if (room.getTile(tx, ty) == TileType.FLOOR && room.getFloorTileOverride(tx, ty) == null) {
                String vent = rand.nextInt(10) < 6
                        ? "/floors/floor2/tiles/tile_steam_vent.gif"
                        : "/floors/floor2/tiles/tile_steam_vent_idle.png";
                room.setFloorTileOverride(tx, ty, vent);
            }
        }

        String[] concreteAccents = {
                "/floors/floor2/tiles/tile_concrete_cracked_b.png",
                "/floors/floor2/tiles/tile_floor_rust_stained.png",
                "/floors/floor2/tiles/tile_floor_oil_slick.png"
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
            placeBossDoorForeshadow(room, worldMap, "/floors/floor2/tiles/tile_floor_oil_slick.png",
                    "/floors/floor2/tiles/tile_steam_vent.gif", null);
        }

        // 3. North-wall industrial masonry:
        //    base concrete wall on rows 2 & 3, with cracked/brick bays and random clean/rusty pipe runs
        int northTopY = room.getPadY() + 1;
        int northMidY = room.getPadY() + 2;
        int northBotY = room.getPadY() + 3;
        int brickBayStart = floorMinX + 2 + rand.nextInt(Math.max(1, (floorMaxX - floorMinX) / 2));
        int brickBayLen = 4 + rand.nextInt(4);

        for (int tx = floorMinX; tx <= floorMaxX; tx++) {
            if (room.getTile(tx, northTopY) == TileType.WALL && rand.nextInt(10) < 4) {
                room.setWallTileOverride(tx, northTopY, "/floors/floor2/tiles/wall_top_rim_b.png");
            }
            if (room.getTile(tx, northMidY) == TileType.WALL) {
                if (tx >= brickBayStart && tx < brickBayStart + brickBayLen) {
                    room.setWallTileOverride(tx, northMidY, "/floors/floor2/tiles/wall_baseboard_b.png");
                } else if (rand.nextInt(10) < 3) {
                    room.setWallTileOverride(tx, northMidY, "/floors/floor2/tiles/wall_concrete_cracked.png");
                }
            }
            if (room.getTile(tx, northBotY) == TileType.WALL && rand.nextInt(10) < 2) {
                room.setWallTileOverride(tx, northBotY, "/floors/floor2/tiles/wall_concrete_cracked.png");
            }
        }

        // Render random pipe runs (rusty iron & clean copper) across the concrete lower wall
        int pipeRuns = room.getRoomSize() == Room.RoomSize.BIG ? 5 : 3;
        int span = Math.max(1, floorMaxX - floorMinX + 1);
        for (int run = 0; run < pipeRuns; run++) {
            int startX = floorMinX + 1 + rand.nextInt(Math.max(1, span - 3));
            boolean copperClean = rand.nextBoolean();
            int len = copperClean ? 1 : (2 + rand.nextInt(3)); // copper tile has a 90-deg elbow, iron tiles chain horizontally
            for (int dx = 0; dx < len && startX + dx <= floorMaxX; dx++) {
                int tx = startX + dx;
                if (room.getTile(tx, northBotY) != TileType.WALL) {
                    break;
                }
                room.setWallTileOverride(tx, northBotY, copperClean
                        ? "/floors/floor2/tiles/wall_pipe_copper.png"
                        : "/floors/floor2/tiles/wall_bottom_rim.png");
            }
        }
    }

    private static void addFloor2WallDecals(Room room, Random rand) {
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int ts = Room.TILE_SIZE;
        int northTopY = (room.getPadY() + 1) * ts;
        int northMidY = (room.getPadY() + 2) * ts;
        int northBotY = (room.getPadY() + 3) * ts;
        boolean big = room.getRoomSize() == Room.RoomSize.BIG;

        // Vertical pipe risers, gauges, junction boxes, red valves, animated leaking pipes, hanging chains
        String[] wallSpecs = {
                "/floors/floor2/props/prop_pipe_bundle_vertical.png",
                "/floors/floor2/props/prop_pressure_gauge_panel.png",
                "/floors/floor2/props/prop_electrical_junction_box.png",
                "/floors/floor2/props/prop_red_valve_wheel.png",
                "/floors/floor2/props/prop_leaking_pipe.gif",
                "/floors/floor2/props/prop_hanging_chains.png"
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
                // hanging chains from upper North rim
                decal = new RoomDecal(sprite, tx * ts + 3, northTopY + 2, 26, 38);
            }
            if (canPlaceWallDecal(room, decal)) {
                room.addWallDecal(decal);
            }
        }
    }

    // =========================================================================
    // FLOOR 3: LEVEL_3_OFFICE ("The Office")
    // =========================================================================

    static List<SpecimenContainer> applySpecimenRoomLayout(Room room) {
        int centerX = room.getWidth() * Room.TILE_SIZE / 2;
        int centerY = room.getCenterSpawnPosition(0, 0).y;
        int top = (room.getPadY() + 5) * Room.TILE_SIZE;
        int tankSize = 96;
        int bottom = 2 * centerY - top - tankSize;
        int left = centerX - 5 * Room.TILE_SIZE - tankSize / 2;
        int right = centerX + 5 * Room.TILE_SIZE - tankSize / 2;
        List<SpecimenContainer> containers = List.of(
                createSpecimenTank(room, SpecimenType.DULLER, left, top, tankSize, tankSize),
                createSpecimenTank(room, SpecimenType.FACELING, left, bottom, tankSize, tankSize),
                createSpecimenTank(room, SpecimenType.WRETCH, right, top, tankSize, tankSize),
                createSpecimenTank(room, SpecimenType.DUCK, right, bottom, tankSize, tankSize));

        for (SpecimenContainer container : containers) {
            Rectangle bounds = container.getProp().getBounds();
            room.addLight(new LightSource(LightSource.Type.POINT,
                    bounds.getCenterX(), bounds.getCenterY(), 118f,
                    new Color(125, 199, 218), 0.57f, false));
        }
        room.addLight(new LightSource(LightSource.Type.OVERHEAD_PANEL,
                centerX, centerY,
                195f, new Color(148, 184, 218), 0.44f, false));
        return containers;
    }

    private static SpecimenContainer createSpecimenTank(Room room, SpecimenType type,
                                                        int x, int y, int width, int height) {
        RoomProp prop = new RoomProp(type.getIdleSpritePath(), x, y, width, height, true);
        room.addProp(prop);
        return new SpecimenContainer(type, prop);
    }

    static ExitTerminal applyExitRoomLayout(Room room) {
        int width = 66;
        int height = 58;
        Point position = room.getCenterSpawnPosition(width, height);
        ExitTerminal terminal = new ExitTerminal(new RoomProp("/floors/floor3/props/monitor_crt_phosphor.png",
                position.x, position.y, width, height, true));
        room.addProp(terminal.getProp());
        room.addLight(new LightSource(LightSource.Type.POINT,
                position.x + width / 2.0, position.y + height, 105f,
                new Color(97, 223, 166), 0.55f, false));

        return terminal;
    }

    /** Overload kept for backwards compatibility without a WorldMap reference. */
    public static List<Point> applyFloor3Layout(Room room, Random rand, AmmoPickup.Kind ammoKind) {
        return applyFloor3Layout(room, rand, ammoKind, null);
    }

    /**
     * Applies Floor 3 ("The Office") layouts, linoleum-plus-carpet floor zones, office wall features,
     * paired desk/chair/PC dressing, animated flickering vending machines, and anomalies.
     */
    public static List<Point> applyFloor3Layout(Room room, Random rand,
                                                AmmoPickup.Kind ammoKind, WorldMap worldMap) {
        List<Point> pickupAnchors = new ArrayList<>();
        if (room == null) {
            return pickupAnchors;
        }

        Room.RoomType type = room.getRoomType();
        if (type == Room.RoomType.SPAWN) {
            applySpecimenRoomLayout(room);
            return pickupAnchors;
        }
        if (type == Room.RoomType.BOSS) {
            placeDullerRoomPillars(room);
            return pickupAnchors;
        }

        paintFloor3TilesAndWalls(room, rand, worldMap);
        String[] pattern;
        if (room.getRoomSize() == Room.RoomSize.SMALL) {
            pattern = FLOOR3_SMALL_TEMPLATES[rand.nextInt(FLOOR3_SMALL_TEMPLATES.length)];
        } else {
            pattern = FLOOR3_SCREEN_TEMPLATES[rand.nextInt(FLOOR3_SCREEN_TEMPLATES.length)];
        }

        applyPatternToRoom(room, pattern, true, rand, pickupAnchors, (ch, tx, ty) -> {
            RoomProp prop = createFloor3Prop(ch, tx, ty, rand);
            if (prop != null && canPlaceSolidProp(room, prop)) {
                room.addProp(prop);
                if (ch == 'D' || ch == 'C') {
                    String openSprite = prop.spriteKey().replace(".png", "_open.png");
                    addContainerPickup(room, prop, openSprite, rand, ammoKind, worldMap);
                } else if (ch == 'G' && prop.spriteKey().endsWith("/trash_can_overflowing.png")) {
                    addContainerPickup(room, prop, "/floors/floor3/props_addon/trash_can_searched.png",
                            rand, ammoKind, worldMap);
                }
                if (ch == 'D') {
                    addPairedDeskDressing(room, prop, ch == 'D', rand);
                }
            }
        });

        addOfficeClutter(room, rand, worldMap);
        return pickupAnchors;
    }

    private static void placeDullerRoomPillars(Room room) {
        // Leave three full walkable tiles between the columns and the north/south walls.
        for (int x : new int[]{7, room.getWidth() - 8}) {
            for (int y : new int[]{7, room.getHeight() - 6}) {
                room.setTile(x, y, TileType.WALL);
                room.addPillarCenter(x * Room.TILE_SIZE + Room.TILE_SIZE / 2,
                        y * Room.TILE_SIZE + Room.TILE_SIZE / 2);
            }
        }
    }

    private static void paintFloor3TilesAndWalls(Room room, Random rand, WorldMap worldMap) {
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int floorMinY = room.getPadY() + 4;
        int floorMaxY = room.getHeight() - room.getPadY() - 3;
        boolean isBoss = room.getRoomType() == Room.RoomType.BOSS;
        boolean isSpawn = room.getRoomType() == Room.RoomType.SPAWN;
        boolean nearBoss = worldMap != null && worldMap.isConnectedToBoss(room);

        // 1. Cohesive ribbed grey carpet island inside linoleum perimeter walkways
        if (!isSpawn) {
            int insetX = room.getRoomSize() == Room.RoomSize.SMALL ? 2 : 3;
            int insetY = room.getRoomSize() == Room.RoomSize.SMALL ? 1 : 2;
            int cMinX = floorMinX + insetX;
            int cMaxX = floorMaxX - insetX;
            int cMinY = floorMinY + insetY;
            int cMaxY = floorMaxY - insetY;

            for (int tx = cMinX; tx <= cMaxX; tx++) {
                for (int ty = cMinY; ty <= cMaxY; ty++) {
                    if (room.getTile(tx, ty) != TileType.FLOOR) {
                        continue;
                    }
                    int roll = rand.nextInt(200);
                    String tile;
                    if (roll < 168) {
                        tile = "/floors/floor3/tiles/floor_carpet_clean.png";
                    } else if (roll < 193) {
                        tile = "/floors/floor3/tiles/floor_carpet_scuffed.png";
                    } else if (roll < 197) {
                        tile = "/floors/floor3/tiles/floor_carpet_power_hatch.png";
                    } else {
                        tile = "/floors/floor3/tiles/floor_carpet_water_puddle.png";
                    }
                    room.setFloorTileOverride(tx, ty, tile);
                }
            }
        }

        // 2. Linoleum corridor accents (footprints & HVAC grates outside the carpet island)
        int linoleumCount = room.getRoomSize() == Room.RoomSize.BIG ? 10 : 5;
        for (int i = 0; i < linoleumCount; i++) {
            int tx = floorMinX + rand.nextInt(Math.max(1, floorMaxX - floorMinX + 1));
            int ty = floorMinY + rand.nextInt(Math.max(1, floorMaxY - floorMinY + 1));
            if (room.getTile(tx, ty) == TileType.FLOOR && room.getFloorTileOverride(tx, ty) == null) {
                room.setFloorTileOverride(tx, ty, rand.nextInt(10) < 6
                        ? "/floors/floor3/tiles/floor_linoleum_footprints.png"
                        : "/floors/floor3/tiles/floor_linoleum_hvac_grate.png");
            }
        }

        // Hazard trim framing any doorway leading into the Boss room
        if (nearBoss && worldMap != null) {
            placeBossDoorForeshadow(room, worldMap, null, null,
                    "/floors/floor3/tiles/floor_linoleum_hazard_trim.png");
        }

        // 3. North-wall Office architecture:
        //    row 2 = smooth office wall with occasional hairline cracks & tape seams
        //    row 3 = rhythmic frosted windows + fire alarm/PA + utility outlets + weathering/anomalies
        int northMidY = room.getPadY() + 2;
        int northBotY = room.getPadY() + 3;
        int span = floorMaxX - floorMinX + 1;

        for (int tx = floorMinX; tx <= floorMaxX; tx++) {
            if (room.getTile(tx, northMidY) == TileType.WALL) {
                int r = rand.nextInt(100);
                if (r < 12) {
                    room.setWallTileOverride(tx, northMidY, "/floors/floor3/tiles/wall_smooth_crack.png");
                } else if (r < 22) {
                    room.setWallTileOverride(tx, northMidY, "/floors/floor3/tiles/wall_smooth_tape_seam.png");
                }
            }
        }

        // Rhythmic frosted windows (avoiding North doorway tiles)
        int windowSpacing = room.getRoomSize() == Room.RoomSize.BIG ? 6 : 5;
        int windowOffset = 2 + rand.nextInt(2);
        for (int tx = floorMinX + windowOffset; tx <= floorMaxX - 2; tx += windowSpacing) {
            if (room.getTile(tx, northBotY) == TileType.WALL
                    && room.getTile(tx, northMidY) == TileType.WALL) {
                room.setWallTileOverride(tx, northBotY, "/floors/floor3/tiles/wall_white_frosted_window.png");
            }
        }

        // Place 1 fire alarm / PA box near one side of the room
        int alarmX = rand.nextBoolean() ? floorMinX + 1 : floorMaxX - 1;
        if (room.getTile(alarmX, northBotY) == TileType.WALL
                && room.getWallTileOverride(alarmX, northBotY) == null) {
            room.setWallTileOverride(alarmX, northBotY, "/floors/floor3/tiles/wall_white_fire_alarm_pa.png");
        }

        // Eerie Backrooms void cracks in Boss room (2) or occasional Normal rooms (20%)
        if (isBoss || (!isSpawn && rand.nextInt(5) == 0)) {
            int cracks = isBoss ? 2 : 1;
            for (int c = 0; c < cracks; c++) {
                int cx = floorMinX + 2 + rand.nextInt(Math.max(1, span - 4));
                if (room.getTile(cx, northBotY) == TileType.WALL
                        && room.getWallTileOverride(cx, northBotY) == null) {
                    room.setWallTileOverride(cx, northBotY, "/floors/floor3/tiles/wall_white_void_crack.png");
                }
            }
        }

        // Fill remaining wall detail accents on open row-3 tiles
        String[] officeWallDetails = {
                "/floors/floor3/tiles/wall_white_hvac_grille.png",
                "/floors/floor3/tiles/wall_white_light_switch.png",
                "/floors/floor3/tiles/wall_white_outlet_rj45.png",
                "/floors/floor3/tiles/wall_white_soot_outlet.png",
                "/floors/floor3/tiles/wall_white_thermostat_badge.png",
                "/floors/floor3/tiles/wall_white_seam_rail.png",
                "/floors/floor3/tiles/wall_white_peeling_paint.png",
                "/floors/floor3/tiles/wall_white_water_leak.png",
                "/floors/floor3/tiles/wall_white_broken_studs.png",
                "/floors/floor3/tiles/wall_white_clock.png",
                "/floors/floor3/tiles/wall_white_whiteboard.png",
                "/floors/floor3/tiles/wall_white_fluorescent.png"
        };
        int detailSlots = room.getRoomSize() == Room.RoomSize.BIG ? 8 : 4;
        for (int i = 0; i < detailSlots; i++) {
            int tx = floorMinX + rand.nextInt(Math.max(1, span));
            if (room.getTile(tx, northBotY) == TileType.WALL
                    && room.getWallTileOverride(tx, northBotY) == null) {
                room.setWallTileOverride(tx, northBotY,
                        officeWallDetails[rand.nextInt(officeWallDetails.length)]);
            }
        }
    }

    private static void addSpawnNote(Room room) {
        int preferredTileX = room.getWidth() / 2 - 3;
        int boardY = (room.getPadY() + 2) * Room.TILE_SIZE;
        int minTileX = room.getPadX() + 2;
        int maxTileX = room.getWidth() - room.getPadX() - 4;
        int bestDistance = Integer.MAX_VALUE;
        RoomDecal bestPosition = null;

        for (int tx = minTileX; tx <= maxTileX; tx++) {
            int distance = Math.abs(tx - preferredTileX);
            RoomDecal note = new RoomDecal("/floors/floor3/props_addon/prop_whiteboard_notes.png",
                    tx * Room.TILE_SIZE, boardY, 64, 44, 0, false, 1.0f, "boss1");
            if (distance < bestDistance && canPlaceWallDecal(room, note)) {
                bestPosition = note;
                bestDistance = distance;
            }
        }

        room.addWallDecal(bestPosition);
    }

    private static void addFloor3SpawnRoomProps(Room room, Random rand) {
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int floorMinY = room.getPadY() + 4;

        RoomProp plant = new RoomProp("/floors/floor3/props_addon/prop_potted_dead_plant.png",
                (floorMinX + 2) * Room.TILE_SIZE,
                (floorMinY + 2) * Room.TILE_SIZE,
                24, 34, true);
        if (canPlaceSolidProp(room, plant)) {
            room.addProp(plant);
        }

        if (rand.nextBoolean()) {
            RoomProp cooler = new RoomProp("/floors/floor3/props_addon/prop_water_cooler_intact.png",
                    (floorMaxX - 2) * Room.TILE_SIZE,
                    (floorMinY + 2) * Room.TILE_SIZE,
                    19, 54, true);
            if (canPlaceSolidProp(room, cooler)) {
                room.addProp(cooler);
            }
        }
    }

    private static RoomProp createFloor3Prop(char token, int tx, int ty, Random rand) {
        int px = tx * Room.TILE_SIZE;
        int py = ty * Room.TILE_SIZE;
        return switch (token) {
            case 'D' -> new RoomProp("/floors/floor3/props/desk_wood_front.png", px - 10, py - 4, 66, 44, true);
            case 'C' -> rand.nextBoolean()
                    ? new RoomProp("/floors/floor3/props/cabinet_tall_4drawer.png", px + 2, py - 18, 27, 60, true)
                    : new RoomProp("/floors/floor3/props/cabinet_short_2drawer.png", px + 1, py - 4, 25, 33, true);
            case 'H' -> new RoomProp("/floors/floor3/props_addon/prop_cubicle_partition_h.png", px - 10, py - 4, 64, 43, true);
            case 'V' -> new RoomProp("/floors/floor3/props_addon/prop_cubicle_partition_v.png", px + 2, py - 18, 28, 56, true);
            case 'B' -> new RoomProp("/floors/floor3/props_addon/prop_cardboard_boxes_stacked.png", px - 4, py - 4, 35, 32, true);
            case 'S' -> new RoomProp("/floors/floor3/props_addon/prop_cardboard_box_single.png", px + 2, py + 2, 28, 28, true);
            case 'X' -> new RoomProp("/floors/floor3/props_addon/prop_office_printer_copier.png", px - 7, py - 9, 46, 41, true);
            case 'W' -> new RoomProp("/floors/floor3/props_addon/prop_water_cooler_intact.png", px + 4, py - 16, 19, 54, true);
            case 'K' -> new RoomProp("/floors/floor3/props_addon/prop_water_cooler_knocked.png", px - 7, py + 2, 46, 29, true);
            case 'M' -> {
                int roll = rand.nextInt(10);
                String sprite = roll < 5
                        ? "/floors/floor3/props_addon/prop_vending_machine_flicker.gif"
                        : (roll < 8
                                ? "/floors/floor3/props_addon/prop_vending_machine_on.png"
                                : "/floors/floor3/props_addon/prop_vending_machine_off.png");
                yield new RoomProp(sprite, px - 3, py - 20, 48, 71, true);
            }
            case 'G' -> {
                int roll = rand.nextInt(3);
                String sprite = switch (roll) {
                    case 0 -> "/floors/floor3/props/trash_can_overflowing.png";
                    case 1 -> "/floors/floor3/props/trash_can_empty.png";
                    default -> "/floors/floor3/props_addon/trash_can_tipped_empty.png";
                };
                int w = sprite.contains("tipped") ? 28 : 22;
                int h = sprite.contains("tipped") ? 24 : 28;
                yield new RoomProp(sprite, px + 4, py + 2, w, h, true);
            }
            default -> null;
        };
    }
    /**
     * Adds non-blocking swivel chairs and side PC towers / CRT monitors beside placed desks
     * so Floor 3 workstations feel lived-in without obstructing player navigation.
     */
    private static void addPairedDeskDressing(Room room, RoomProp desk, boolean facingFront, Random rand) {
        if (rand.nextInt(10) < 7) {
            String chairSprite = facingFront
                    ? "/floors/floor3/props/chair_swivel_front.png"
                    : "/floors/floor3/props/chair_swivel_rear.png";
            int chairX = desk.x() + (desk.width() - 22) / 2;
            int chairY = facingFront ? (desk.y() - 18) : (desk.y() + desk.height() - 6);
            RoomProp chair = new RoomProp(chairSprite, chairX, chairY, 22, 30, false);
            if (isNonSolidPropClear(room, chair)) {
                room.addProp(chair);
            }
        }
        if (rand.nextInt(10) < 4) {
            boolean useCrt = rand.nextBoolean();
            String techSprite = useCrt
                    ? "/floors/floor3/props/monitor_crt_phosphor.png"
                    : "/floors/floor3/props/pc_tower_cables.png";
            int w = useCrt ? 22 : 20;
            int h = useCrt ? 24 : 26;
            int sideX = rand.nextBoolean() ? (desk.x() + desk.width() + 2) : (desk.x() - w - 2);
            int sideY = desk.y() + desk.height() - h;
            RoomProp tech = new RoomProp(techSprite, sideX, sideY, w, h, false);
            if (isNonSolidPropClear(room, tech)) {
                room.addProp(tech);
            }
        }
    }

    private static void addOfficeClutter(Room room, Random rand, WorldMap worldMap) {
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int floorMinY = room.getPadY() + 4;
        int floorMaxY = room.getHeight() - room.getPadY() - 3;
        int ts = Room.TILE_SIZE;
        boolean isBoss = room.getRoomType() == Room.RoomType.BOSS;
        boolean nearBoss = worldMap != null && worldMap.isConnectedToBoss(room);

        // 1. Non-blocking office floor clutter (documents, coffee spill, wet floor sign, shattered glass)
        String[] floorSprites = {
                "/floors/floor3/props/clutter_scattered_documents.png",
                "/floors/floor3/props/clutter_shattered_glass.png",
                "/floors/floor3/props_addon/prop_coffee_mug_spill.png",
                "/floors/floor3/props_addon/prop_wet_floor_sign.png"
        };

        int decalCount = room.getRoomSize() == Room.RoomSize.BIG ? 10 : 6;
        for (int i = 0; i < decalCount; i++) {
            int tx = floorMinX + rand.nextInt(Math.max(1, floorMaxX - floorMinX + 1));
            int ty = floorMinY + rand.nextInt(Math.max(1, floorMaxY - floorMinY + 1));
            if (room.isTileSolid(tx, ty)) {
                continue;
            }
            String sprite = floorSprites[rand.nextInt(floorSprites.length)];
            int w = sprite.contains("documents") ? 36
                    : (sprite.contains("wet_floor") ? 24 : 30);
            int h = sprite.contains("documents") ? 24
                    : (sprite.contains("wet_floor") ? 32 : 28);
            room.addFloorDecal(new RoomDecal(sprite, tx * ts, ty * ts, w, h, 0, rand.nextBoolean(), 0.92f));
        }

        // 2. North-wall accents (whiteboard, frozen/melting clock, green/red EXIT sign, hanging wires)
        int northTopY = (room.getPadY() + 1) * ts;
        int northMidY = (room.getPadY() + 2) * ts;
        String[] wallAccents = {
                "/floors/floor3/props_addon/prop_whiteboard_notes.png",
                "/floors/floor3/props_addon/prop_wall_clock_frozen.png",
                (isBoss || rand.nextInt(5) == 0)
                        ? "/floors/floor3/props_addon/prop_wall_clock_melting.png"
                        : "/floors/floor3/props_addon/prop_wall_clock_frozen.png",
                (isBoss || nearBoss)
                        ? "/floors/floor3/props_addon/prop_exit_sign_red.png"
                        : "/floors/floor3/props_addon/prop_exit_sign_green.png",
                "/floors/floor3/props_addon/prop_hanging_wires_a.png",
                "/floors/floor3/props_addon/prop_hanging_wires_b.png"
        };

        int accentCount = room.getRoomSize() == Room.RoomSize.BIG ? 6 : 3;
        for (int i = 0; i < accentCount; i++) {
            int tx = floorMinX + 1 + rand.nextInt(Math.max(1, floorMaxX - floorMinX - 1));
            String sprite = wallAccents[rand.nextInt(wallAccents.length)];
            RoomDecal decal;
            if (sprite.contains("whiteboard")) {
                decal = new RoomDecal(sprite, tx * ts, northMidY + 2, 42, 30);
            } else if (sprite.contains("melting")) {
                decal = new RoomDecal(sprite, tx * ts + 4, northMidY - 4, 24, 30);
            } else if (sprite.contains("clock")) {
                decal = new RoomDecal(sprite, tx * ts + 4, northMidY - 4, 24, 24);
            } else if (sprite.contains("exit_sign_red")) {
                decal = new RoomDecal(sprite, tx * ts + 2, northTopY + 4, 26, 22);
            } else if (sprite.contains("exit_sign")) {
                decal = new RoomDecal(sprite, tx * ts + 2, northTopY + 6, 28, 16);
            } else if (sprite.contains("wires_a")) {
                decal = new RoomDecal(sprite, tx * ts + 8, northTopY + 2, 16, 44);
            } else {
                decal = new RoomDecal(sprite, tx * ts + 2, northTopY + 2, 28, 36);
            }
            if (canPlaceWallDecal(room, decal)) {
                room.addWallDecal(decal);
            }
        }
    }

    // =========================================================================
    // Shared Pattern & Placement Helpers
    // =========================================================================

    @FunctionalInterface
    private interface CellPlacer {
        void place(char token, int tx, int ty);
    }

    private static void applyPatternToRoom(Room room, String[] pattern, boolean allowMirror,
                                           Random rand, List<Point> pickupAnchors, CellPlacer placer) {
        boolean flipX = allowMirror && rand.nextBoolean();
        boolean flipY = allowMirror && rand.nextBoolean();

        int innerMinX = room.getPadX() + 4; // 2-tile walkable buffer inside inner walls
        int innerMaxX = room.getWidth() - room.getPadX() - 5;
        int innerMinY = room.getPadY() + 6;
        int innerMaxY = room.getHeight() - room.getPadY() - 5;

        int availW = Math.max(1, innerMaxX - innerMinX + 1);
        int availH = Math.max(1, innerMaxY - innerMinY + 1);
        int patH = pattern.length;
        int patW = pattern[0].length();
        int centerRadius = room.getRoomType() == Room.RoomType.BOSS ? 3 : 1;

        for (int py = 0; py < patH; py++) {
            int srcY = flipY ? (patH - 1 - py) : py;
            String row = pattern[srcY];
            for (int px = 0; px < patW; px++) {
                int srcX = flipX ? (patW - 1 - px) : px;
                char ch = row.charAt(srcX);
                if (ch == '.') {
                    continue;
                }

                int tx = innerMinX + (int) Math.round((px + 0.5) * availW / (double) patW - 0.5);
                int ty = innerMinY + (int) Math.round((py + 0.5) * availH / (double) patH - 0.5);
                tx = Math.max(innerMinX, Math.min(innerMaxX, tx));
                ty = Math.max(innerMinY, Math.min(innerMaxY, ty));

                if (room.isInDoorCorridor(tx, ty)) {
                    continue;
                }
                if (room.isCenterSafeZone(tx, ty, centerRadius)) {
                    continue;
                }

                if (ch == 'P') {
                    pickupAnchors.add(new Point(tx * Room.TILE_SIZE, ty * Room.TILE_SIZE));
                    continue;
                }

                placer.place(ch, tx, ty);
            }
        }
    }

    /** Paints subtle visual foreshadowing inside the doorway corridor leading to the Boss room. */
    private static void placeBossDoorForeshadow(Room room, WorldMap worldMap,
                                                String floorDecalA, String floorDecalB,
                                                String floorTileOverride) {
        int ts = Room.TILE_SIZE;
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int floorMinY = room.getPadY() + 4;
        int floorMaxY = room.getHeight() - room.getPadY() - 3;

        for (Direction dir : Direction.values()) {
            if (!room.hasDoor(dir) || !worldMap.leadsToBoss(room, dir)) {
                continue;
            }
            int offset = room.getDoorOffset(dir);
            int tx = switch (dir) {
                case NORTH, SOUTH -> offset;
                case WEST -> floorMinX;
                case EAST -> floorMaxX;
            };
            int ty = switch (dir) {
                case NORTH -> floorMinY;
                case SOUTH -> floorMaxY;
                case WEST, EAST -> offset;
            };

            if (floorTileOverride != null) {
                if (dir == Direction.NORTH || dir == Direction.SOUTH) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (room.getTile(tx + dx, ty) == TileType.FLOOR) {
                            room.setFloorTileOverride(tx + dx, ty, floorTileOverride);
                        }
                    }
                } else {
                    for (int dy = -1; dy <= 1; dy++) {
                        if (room.getTile(tx, ty + dy) == TileType.FLOOR) {
                            room.setFloorTileOverride(tx, ty + dy, floorTileOverride);
                        }
                    }
                }
            }
            if (floorDecalA != null && room.getTile(tx, ty) == TileType.FLOOR) {
                room.addFloorDecal(new RoomDecal(floorDecalA, tx * ts, ty * ts, ts, ts, 0, false, 0.90f));
            }
            if (floorDecalB != null) {
                int ax = Math.max(floorMinX, Math.min(floorMaxX, tx + (dir == Direction.EAST ? -1 : 1)));
                int ay = Math.max(floorMinY, Math.min(floorMaxY, ty + (dir == Direction.SOUTH ? -1 : 0)));
                if (room.getTile(ax, ay) == TileType.FLOOR) {
                    room.setFloorTileOverride(ax, ay, floorDecalB);
                }
            }
        }
    }

    private static int containerAmmoRounds(AmmoPickup.Kind ammoKind) {
        return ammoKind.containerAmmoRounds();
    }

    private static void addContainerPickup(Room room, RoomProp prop, String openSpritePath,
                                           Random rand, AmmoPickup.Kind ammoKind, WorldMap worldMap) {
        int floorLevel = worldMap != null
                ? worldMap.getFloorLevel()
                : (ammoKind == AmmoPickup.Kind.PISTOL ? 1 : (ammoKind == AmmoPickup.Kind.SHOTGUN ? 2 : 3));
        List<String> availableNotes = worldMap != null ? worldMap.getUnusedContainerNotes() : null;

        Pickup contents;
        if (availableNotes != null && !availableNotes.isEmpty() && rand.nextInt(100) < 20) {
            String noteId = availableNotes.remove(rand.nextInt(availableNotes.size()));
            String prompt = "shift_log".equals(noteId) ? "Ghi chép ca trực" : "Tờ nhắn để lại";
            contents = new NotePickup(prop.x(), prop.y(), noteId, prompt);
        } else {
            int roll = rand.nextInt(100);
            if (roll < 50) {
                contents = new AmmoPickup(prop.x(), prop.y(), containerAmmoRounds(ammoKind), ammoKind);
            } else if (roll < 72) {
                contents = new BandagePickup(prop.x(), prop.y());
            } else if (roll < 88) {
                contents = new KevlarArmorPickup(prop.x(), prop.y());
            } else if (roll < 94) {
                contents = floorLevel == 1
                        ? new AmmoPickup(prop.x(), prop.y(), containerAmmoRounds(ammoKind), ammoKind)
                        : new WeaponPickup(prop.x(), prop.y(), AlmondWater.SPRITE_PATH, new AlmondWater(1));
            } else {
                contents = floorLevel == 1
                        ? new BandagePickup(prop.x(), prop.y())
                        : new LiquidPain(prop.x(), prop.y());
            }
        }
        room.getPickups().add(new ContainerPickup(prop, openSpritePath, contents));
    }

    private static boolean canPlaceWallDecal(Room room, RoomDecal decal) {
        int ts = Room.TILE_SIZE;
        Rectangle bounds = new Rectangle(decal.x(), decal.y(), decal.width(), decal.height());
        int maxTileX = (bounds.x + bounds.width - 1) / ts;
        int maxTileY = (bounds.y + bounds.height - 1) / ts;
        for (int tx = bounds.x / ts; tx <= maxTileX; tx++) {
            for (int ty = bounds.y / ts; ty <= maxTileY; ty++) {
                if (room.getTile(tx, ty) != TileType.WALL) {
                    return false;
                }
                if (isNearWallLightSlot(room, tx, ty)) {
                    return false;
                }
                // Avoid painting wall decals on top of featured window/alarm/void-crack tiles
                String override = room.getWallTileOverride(tx, ty);
                if (override != null && (override.contains("window")
                        || override.contains("fire_alarm")
                        || override.contains("void_crack"))) {
                    return false;
                }
            }
        }

        bounds.grow(4, 4);
        for (RoomDecal existing : room.getWallDecals()) {
            if (bounds.intersects(existing.x(), existing.y(), existing.width(), existing.height())) {
                return false;
            }
        }
        return true;
    }

    /** Reserves a clear horizontal margin around North-wall lamp fixture slots. */
    private static boolean isNearWallLightSlot(Room room, int tx, int ty) {
        if (ty != room.getPadY() + 1 && ty != room.getPadY() + 2) {
            return false;
        }
        int innerLeft = room.getPadX() + 2;
        int innerWidth = room.getWidth() - (room.getPadX() + 2) * 2;
        int lightCount = room.getRoomSize() == Room.RoomSize.BIG
                ? 3 : ((room.getWidth() - room.getPadX() * 2 <= 22) ? 1 : 2);
        for (int i = 0; i < lightCount; i++) {
            int lightTx = innerLeft + (int) Math.round(innerWidth * ((i + 1.0) / (lightCount + 1.0)));
            if (Math.abs(tx - lightTx) <= 1) {
                return true;
            }
        }
        return false;
    }

    private static boolean canPlaceSolidProp(Room room, RoomProp candidate) {
        Rectangle bounds = candidate.getBounds();
        if (room.checkCollision(bounds)) {
            return false;
        }
        for (RoomProp existing : room.getProps()) {
            if (existing.solid() && bounds.intersects(existing.getBounds())) {
                return false;
            }
        }
        int minTx = Math.max(0, bounds.x / Room.TILE_SIZE);
        int maxTx = Math.min(room.getWidth() - 1, (bounds.x + bounds.width - 1) / Room.TILE_SIZE);
        int minTy = Math.max(0, bounds.y / Room.TILE_SIZE);
        int maxTy = Math.min(room.getHeight() - 1, (bounds.y + bounds.height - 1) / Room.TILE_SIZE);
        int centerRadius = room.getRoomType() == Room.RoomType.BOSS ? 3 : 1;
        for (int tx = minTx; tx <= maxTx; tx++) {
            for (int ty = minTy; ty <= maxTy; ty++) {
                if (room.isInDoorCorridor(tx, ty) || room.isCenterSafeZone(tx, ty, centerRadius)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isNonSolidPropClear(Room room, RoomProp candidate) {
        Rectangle bounds = candidate.getBounds();
        if (room.checkCollision(bounds)) {
            return false;
        }
        for (RoomProp existing : room.getProps()) {
            if (bounds.intersects(existing.getBounds())) {
                return false;
            }
        }
        int minTx = Math.max(0, bounds.x / Room.TILE_SIZE);
        int maxTx = Math.min(room.getWidth() - 1, (bounds.x + bounds.width - 1) / Room.TILE_SIZE);
        int minTy = Math.max(0, bounds.y / Room.TILE_SIZE);
        int maxTy = Math.min(room.getHeight() - 1, (bounds.y + bounds.height - 1) / Room.TILE_SIZE);
        for (int tx = minTx; tx <= maxTx; tx++) {
            for (int ty = minTy; ty <= maxTy; ty++) {
                if (room.isInDoorCorridor(tx, ty)) {
                    return false;
                }
            }
        }
        return true;
    }
}
