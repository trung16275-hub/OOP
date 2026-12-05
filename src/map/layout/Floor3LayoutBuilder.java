package map.layout;

import map.Room;
import map.RoomDecal;
import map.TileType;
import map.WorldMap;
import model.floor.experiment.ExitTerminal;
import model.floor.experiment.SpecimenContainer;
import model.floor.experiment.SpecimenType;
import model.lighting.LightSource;
import model.pickup.AmmoPickup;
import model.prop.RoomProp;

import java.awt.Color;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Applies Floor 3 ("The Office") layouts, linoleum/carpet workstation zones,
 * frosted windows, paired desk dressing, vending/cooler props, specimen tanks,
 * exit terminal, and Backrooms wall anomalies.
 */
public final class Floor3LayoutBuilder {

    // D = Desk front, C = Filing cabinet, H/V = Cubicle partitions, B/S = Boxes,
    // X = Copier, W/K = Water coolers, M = Vending machine, G = Trash can, P = Pickup Anchor
    private static final String[][] SCREEN_TEMPLATES = {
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
            {
                    "....V..............V....",
                    "...........C............",
                    "....V......D.......V....",
                    "........................",
                    "........................",
                    "....V......D.......V....",
                    "...........C............",
                    "....V..............V...."
            },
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

    private static final String[][] SMALL_TEMPLATES = {
            {
                    ".C........C.",
                    "............",
                    "............",
                    ".B........S."
            },
            {
                    "............",
                    "..D......X..",
                    "..G......C..",
                    "............"
            },
            {
                    "..V......V..",
                    "..H......H..",
                    "............",
                    ".W...P....G."
            }
    };

    private static final String[] BOSS_ARENA = {
            "........................................",
            "..C..................................C..",
            "..B..................................X..",
            "........................................",
            ".......H.H....................H.H.......",
            ".......D........................D.......",
            "........................................",
            "........................................",
            "........................................",
            "........................................",
            "........................................",
            "........................................",
            ".......D........................D.......",
            ".......H.H....................H.H.......",
            "........................................",
            "..K..................................M..",
            "..C..................................C..",
            "........................................"
    };

    private Floor3LayoutBuilder() {
    }

    /** Populates the Floor 3 specimen spawn room with stasis tanks and laboratory lighting. */
    public static List<SpecimenContainer> applySpecimenRoomLayout(Room room) {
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

    /** Places the central CRT security terminal and emerald status glow in the Floor 3 exit room. */
    public static ExitTerminal applyExitRoomLayout(Room room) {
        int width = 66;
        int height = 58;
        Point position = room.getCenterSpawnPosition(width, height);
        ExitTerminal terminal = new ExitTerminal(new RoomProp("/floor3/props/monitor_crt_phosphor.png",
                position.x, position.y, width, height, true));
        room.addProp(terminal.getProp());
        room.addLight(new LightSource(LightSource.Type.POINT,
                position.x + width / 2.0, position.y + height, 105f,
                new Color(97, 223, 166), 0.55f, false));

        return terminal;
    }

    /** Populates Floor 3 office architecture, furniture containers, and anomaly dressing. */
    public static List<Point> applyLayout(Room room, Random rand,
                                        AmmoPickup.Kind ammoKind, WorldMap worldMap) {
        return applyLayout(room, rand, ammoKind, worldMap, new ArrayList<>(List.of("shift_log", "lost_memo")));
    }

    /** Populates Floor 3 office architecture using a shared floor-wide {@code remainingNotes} pool. */
    public static List<Point> applyLayout(Room room, Random rand,
                                        AmmoPickup.Kind ammoKind, WorldMap worldMap,
                                        List<String> remainingNotes) {
        List<Point> pickupAnchors = new ArrayList<>();
        if (room == null) {
            return pickupAnchors;
        }

        Room.RoomType type = room.getRoomType();
        paintTilesAndWalls(room, rand, worldMap);
        if (type == Room.RoomType.SPAWN || type == Room.RoomType.EXIT) {
            addOfficeClutter(room, rand, worldMap);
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
                if (ch == 'D' || ch == 'C') {
                    String openSprite = prop.spriteKey().replace(".png", "_open.png");
                    LootTable.addContainerPickup(room, prop, openSprite, rand, ammoKind, remainingNotes, true);
                } else if (ch == 'G' && prop.spriteKey().endsWith("/trash_can_overflowing.png")) {
                    LootTable.addContainerPickup(room, prop, "/floor3/props_addon/trash_can_searched.png",
                            rand, ammoKind, remainingNotes, true);
                }
                if (ch == 'D') {
                    addPairedDeskDressing(room, prop, rand);
                }
            }
        });

        addOfficeClutter(room, rand, worldMap);
        return pickupAnchors;
    }

    private static void paintTilesAndWalls(Room room, Random rand, WorldMap worldMap) {
        int floorMinX = room.getPadX() + 2;
        int floorMaxX = room.getWidth() - room.getPadX() - 3;
        int floorMinY = room.getPadY() + 4;
        int floorMaxY = room.getHeight() - room.getPadY() - 3;
        boolean isBoss = room.getRoomType() == Room.RoomType.BOSS;
        boolean isSpawn = room.getRoomType() == Room.RoomType.SPAWN;
        boolean nearBoss = worldMap != null && worldMap.isConnectedToBoss(room);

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
                        tile = "/floor3/tiles/floor_carpet_clean.png";
                    } else if (roll < 193) {
                        tile = "/floor3/tiles/floor_carpet_scuffed.png";
                    } else if (roll < 197) {
                        tile = "/floor3/tiles/floor_carpet_power_hatch.png";
                    } else {
                        tile = "/floor3/tiles/floor_carpet_water_puddle.png";
                    }
                    room.setFloorTileOverride(tx, ty, tile);
                }
            }
        }

        int linoleumCount = room.getRoomSize() == Room.RoomSize.BIG ? 10 : 5;
        for (int i = 0; i < linoleumCount; i++) {
            int tx = floorMinX + rand.nextInt(Math.max(1, floorMaxX - floorMinX + 1));
            int ty = floorMinY + rand.nextInt(Math.max(1, floorMaxY - floorMinY + 1));
            if (room.getTile(tx, ty) == TileType.FLOOR && room.getFloorTileOverride(tx, ty) == null) {
                room.setFloorTileOverride(tx, ty, rand.nextInt(10) < 6
                        ? "/floor3/tiles/floor_linoleum_footprints.png"
                        : "/floor3/tiles/floor_linoleum_hvac_grate.png");
            }
        }

        if (nearBoss && worldMap != null) {
            PropPlacementHelper.placeBossDoorForeshadow(room, worldMap, null, null,
                    "/floor3/tiles/floor_linoleum_hazard_trim.png");
        }

        int northMidY = room.getPadY() + 2;
        int northBotY = room.getPadY() + 3;
        int span = floorMaxX - floorMinX + 1;

        for (int tx = floorMinX; tx <= floorMaxX; tx++) {
            if (room.getTile(tx, northMidY) == TileType.WALL) {
                int r = rand.nextInt(100);
                if (r < 12) {
                    room.setWallTileOverride(tx, northMidY, "/floor3/tiles/wall_smooth_crack.png");
                } else if (r < 22) {
                    room.setWallTileOverride(tx, northMidY, "/floor3/tiles/wall_smooth_tape_seam.png");
                }
            }
        }

        int windowSpacing = room.getRoomSize() == Room.RoomSize.BIG ? 6 : 5;
        int windowOffset = 2 + rand.nextInt(2);
        for (int tx = floorMinX + windowOffset; tx <= floorMaxX - 2; tx += windowSpacing) {
            if (room.getTile(tx, northBotY) == TileType.WALL
                    && room.getTile(tx, northMidY) == TileType.WALL) {
                room.setWallTileOverride(tx, northBotY, "/floor3/tiles/wall_white_frosted_window.png");
            }
        }

        int alarmX = rand.nextBoolean() ? floorMinX + 1 : floorMaxX - 1;
        if (room.getTile(alarmX, northBotY) == TileType.WALL
                && room.getWallTileOverride(alarmX, northBotY) == null) {
            room.setWallTileOverride(alarmX, northBotY, "/floor3/tiles/wall_white_fire_alarm_pa.png");
        }

        if (isBoss || (!isSpawn && rand.nextInt(5) == 0)) {
            int cracks = isBoss ? 2 : 1;
            for (int c = 0; c < cracks; c++) {
                int cx = floorMinX + 2 + rand.nextInt(Math.max(1, span - 4));
                if (room.getTile(cx, northBotY) == TileType.WALL
                        && room.getWallTileOverride(cx, northBotY) == null) {
                    room.setWallTileOverride(cx, northBotY, "/floor3/tiles/wall_white_void_crack.png");
                }
            }
        }

        String[] officeWallDetails = {
                "/floor3/tiles/wall_white_hvac_grille.png",
                "/floor3/tiles/wall_white_light_switch.png",
                "/floor3/tiles/wall_white_outlet_rj45.png",
                "/floor3/tiles/wall_white_soot_outlet.png",
                "/floor3/tiles/wall_white_thermostat_badge.png",
                "/floor3/tiles/wall_white_seam_rail.png",
                "/floor3/tiles/wall_white_peeling_paint.png",
                "/floor3/tiles/wall_white_water_leak.png",
                "/floor3/tiles/wall_white_broken_studs.png",
                "/floor3/tiles/wall_white_clock.png",
                "/floor3/tiles/wall_white_whiteboard.png",
                "/floor3/tiles/wall_white_fluorescent.png"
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

    private static RoomProp createProp(char token, int tx, int ty, Random rand) {
        int px = tx * Room.TILE_SIZE;
        int py = ty * Room.TILE_SIZE;
        return switch (token) {
            case 'D' -> new RoomProp("/floor3/props/desk_wood_front.png", px - 10, py - 4, 66, 44, true);
            case 'C' -> rand.nextBoolean()
                    ? new RoomProp("/floor3/props/cabinet_tall_4drawer.png", px + 2, py - 18, 27, 60, true)
                    : new RoomProp("/floor3/props/cabinet_short_2drawer.png", px + 1, py - 4, 25, 33, true);
            case 'H' -> new RoomProp("/floor3/props_addon/prop_cubicle_partition_h.png", px - 10, py - 4, 64, 43, true);
            case 'V' -> new RoomProp("/floor3/props_addon/prop_cubicle_partition_v.png", px + 2, py - 18, 28, 56, true);
            case 'B' -> new RoomProp("/floor3/props_addon/prop_cardboard_boxes_stacked.png", px - 4, py - 4, 35, 32, true);
            case 'S' -> new RoomProp("/floor3/props_addon/prop_cardboard_box_single.png", px + 2, py + 2, 28, 28, true);
            case 'X' -> new RoomProp("/floor3/props_addon/prop_office_printer_copier.png", px - 7, py - 9, 46, 41, true);
            case 'W' -> new RoomProp("/floor3/props_addon/prop_water_cooler_intact.png", px + 4, py - 16, 19, 54, true);
            case 'K' -> new RoomProp("/floor3/props_addon/prop_water_cooler_knocked.png", px - 7, py + 2, 46, 29, true);
            case 'M' -> {
                int roll = rand.nextInt(10);
                String sprite = roll < 5
                        ? "/floor3/props_addon/prop_vending_machine_flicker.gif"
                        : (roll < 8
                                ? "/floor3/props_addon/prop_vending_machine_on.png"
                                : "/floor3/props_addon/prop_vending_machine_off.png");
                yield new RoomProp(sprite, px - 3, py - 20, 48, 71, true);
            }
            case 'G' -> {
                int roll = rand.nextInt(3);
                String sprite = switch (roll) {
                    case 0 -> "/floor3/props/trash_can_overflowing.png";
                    case 1 -> "/floor3/props/trash_can_empty.png";
                    default -> "/floor3/props_addon/trash_can_tipped_empty.png";
                };
                int w = sprite.contains("tipped") ? 28 : 22;
                int h = sprite.contains("tipped") ? 24 : 28;
                yield new RoomProp(sprite, px + 4, py + 2, w, h, true);
            }
            default -> null;
        };
    }

    private static void addPairedDeskDressing(Room room, RoomProp desk, Random rand) {
        if (rand.nextInt(10) < 7) {
            int chairX = desk.x() + (desk.width() - 22) / 2;
            int chairY = desk.y() - 18;
            RoomProp chair = new RoomProp("/floor3/props/chair_swivel_front.png", chairX, chairY, 22, 30, false);
            if (PropPlacementHelper.isNonSolidPropClear(room, chair)) {
                room.addProp(chair);
            }
        }
        if (rand.nextInt(10) < 4) {
            boolean useCrt = rand.nextBoolean();
            String techSprite = useCrt
                    ? "/floor3/props/monitor_crt_phosphor.png"
                    : "/floor3/props/pc_tower_cables.png";
            int w = useCrt ? 22 : 20;
            int h = useCrt ? 24 : 26;
            int sideX = rand.nextBoolean() ? (desk.x() + desk.width() + 2) : (desk.x() - w - 2);
            int sideY = desk.y() + desk.height() - h;
            RoomProp tech = new RoomProp(techSprite, sideX, sideY, w, h, false);
            if (PropPlacementHelper.isNonSolidPropClear(room, tech)) {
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

        String[] floorSprites = {
                "/floor3/props/clutter_scattered_documents.png",
                "/floor3/props/clutter_shattered_glass.png",
                "/floor3/props_addon/prop_coffee_mug_spill.png",
                "/floor3/props_addon/prop_wet_floor_sign.png"
        };

        int decalCount = room.getRoomSize() == Room.RoomSize.BIG ? 10 : 6;
        for (int i = 0; i < decalCount; i++) {
            int tx = floorMinX + rand.nextInt(Math.max(1, floorMaxX - floorMinX + 1));
            int ty = floorMinY + rand.nextInt(Math.max(1, floorMaxY - floorMinY + 1));
            if (room.isTileSolid(tx, ty)) {
                continue;
            }
            String sprite = floorSprites[rand.nextInt(floorSprites.length)];
            int w = sprite.contains("documents") ? 36 : (sprite.contains("wet_floor") ? 24 : 30);
            int h = sprite.contains("documents") ? 24 : (sprite.contains("wet_floor") ? 32 : 28);
            room.addFloorDecal(new RoomDecal(sprite, tx * ts, ty * ts, w, h, 0, rand.nextBoolean(), 0.92f));
        }

        int northTopY = (room.getPadY() + 1) * ts;
        int northMidY = (room.getPadY() + 2) * ts;
        String[] wallAccents = {
                "/floor3/props_addon/prop_whiteboard_notes.png",
                "/floor3/props_addon/prop_wall_clock_frozen.png",
                (isBoss || rand.nextInt(5) == 0)
                        ? "/floor3/props_addon/prop_wall_clock_melting.png"
                        : "/floor3/props_addon/prop_wall_clock_frozen.png",
                (isBoss || nearBoss)
                        ? "/floor3/props_addon/prop_exit_sign_red.png"
                        : "/floor3/props_addon/prop_exit_sign_green.png",
                "/floor3/props_addon/prop_hanging_wires_a.png",
                "/floor3/props_addon/prop_hanging_wires_b.png"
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
            if (PropPlacementHelper.canPlaceWallDecal(room, decal)) {
                room.addWallDecal(decal);
            }
        }
    }
}
