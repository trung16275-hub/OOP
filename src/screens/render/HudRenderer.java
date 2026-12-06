package screens.render;

import game.MainGame;
import map.Direction;
import map.FloorTheme;
import map.Room;
import map.WorldMap;
import model.combatant.enemy.Enemy;
import model.combatant.enemy.boss.Boss;
import model.combatant.enemy.boss.BossEncounterMember;
import model.combatant.player.Player;
import model.floor.FloorMechanic;
import model.floor.darkness.DarknessController;
import model.floor.darkness.DarknessState;
import model.floor.experiment.ExperimentController;
import model.floor.pipedream.PipeDreamMechanic;
import model.note.EnemyNote;
import model.pickup.LiquidPain;
import model.pickup.Pickup;
import model.pickup.key.Floor3KeyPickup;
import model.weapon.AlmondWater;
import model.weapon.Weapon;
import model.weapon.firearm.Ak47;
import model.weapon.firearm.Firearm;
import model.weapon.firearm.Pistol;
import model.weapon.firearm.Shotgun;
import model.weapon.melee.Bat;
import screens.assets.AssetLoader;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.List;

/** Draws the camcorder-telemetry HUD, loadout dock, boss bar, and physical lore notes. */
final class HudRenderer {
    private static final int MINIMAP_CELL = 11;
    private static final int MINIMAP_GAP = 3;
    private static final int MINIMAP_GRID = WorldMap.GRID_SIZE;
    private static final int MINIMAP_W = MINIMAP_GRID * MINIMAP_CELL + (MINIMAP_GRID - 1) * MINIMAP_GAP;
    private static final int MINIMAP_H = MINIMAP_W;
    private static final int MINIMAP_PAD = 6;
    private static final int MINIMAP_RIGHT_MARGIN = 18;
    private static final int MINIMAP_TOP_Y = 34;
    private static final int MINIMAP_BOTTOM_Y = MINIMAP_TOP_Y + MINIMAP_H + MINIMAP_PAD * 2;

    private final RoomRenderer roomRenderer;
    private final BufferedImage armorImage;
    private final BufferedImage heartImage;
    private final BufferedImage bulletImage;
    private final BufferedImage redVignetteImage;

    private final BufferedImage ak47Icon;
    private final BufferedImage shotgunIcon;
    private final BufferedImage pistolIcon;
    private final BufferedImage batIcon;
    private final BufferedImage almondWaterIcon;

    private final BufferedImage floor1KeyIcon;
    private final BufferedImage floor2KeyIcon;
    private final BufferedImage floor3KeyIcon;

    HudRenderer(RoomRenderer roomRenderer) {
        this.roomRenderer = roomRenderer;
        armorImage = AssetLoader.loadImage("/ui/hud/armor.png");
        heartImage = AssetLoader.loadImage("/ui/hud/heart.png");
        bulletImage = AssetLoader.loadImage("/ui/hud/bullet.png");
        redVignetteImage = AssetLoader.loadImage("/vfx/overlays/vfx_red_vignette_lowhp.png");

        ak47Icon = AssetLoader.loadImage("/pickups/weapons/item_ak47.png");
        shotgunIcon = AssetLoader.loadImage("/pickups/weapons/item_shotgun.png");
        pistolIcon = AssetLoader.loadImage("/pickups/weapons/item_pistol.png");
        batIcon = AssetLoader.loadImage("/pickups/weapons/item_baseball_bat.png");
        almondWaterIcon = AssetLoader.loadImage(AlmondWater.SPRITE_PATH);

        floor1KeyIcon = AssetLoader.loadImage("/pickups/keys/key_floor1_keycard.png");
        floor2KeyIcon = AssetLoader.loadImage("/pickups/keys/key_floor2_valve_brass.png");
        floor3KeyIcon = AssetLoader.loadImage("/pickups/keys/key_floor3_fuse_chip.png");
    }

    void render(Graphics2D g2, Player player, Room room, WorldMap worldMap, FloorMechanic mechanic) {
        Graphics2D hud = (Graphics2D) g2.create();
        try {
            hud.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            hud.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            if (player != null && !player.isDead()) {
                renderDangerVignette(hud, player, mechanic);
            }

            // Subtle VHS viewfinder corner anchors
            HudTheme.drawCornerBrackets(hud, 10, 10,
                    MainGame.WINDOW_WIDTH - 20, MainGame.WINDOW_HEIGHT - 20, 10, HudTheme.OSD_BRACKET_FAINT);

            if (worldMap != null) {
                renderFloorTagAndMiniMap(hud, worldMap);
            }

            if (player != null) {
                int cursorY = renderTopLeftTelemetry(hud, player, worldMap, mechanic);
                if (player.hasDamageReductionBuff()) {
                    renderLiquidPainBuff(hud, player, cursorY);
                }
            }

            renderTopCenterBanner(hud, player, room, worldMap, mechanic);

            boolean bossBarVisible = renderBossHealthBar(hud, room);
            if (player != null && !player.isDead()) {
                renderInteractionPrompt(hud, player, room, worldMap, mechanic, bossBarVisible);
            }
        } finally {
            hud.dispose();
        }
    }

    private void renderDangerVignette(Graphics2D g2, Player player, FloorMechanic mechanic) {
        double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 240.0);
        float infectionAlpha = (mechanic instanceof PipeDreamMechanic && player.getInfection() >= 100)
                ? (float) (0.30 + 0.26 * pulse)
                : 0f;
        float lowHpAlpha = (player.getMaxHp() > 0 && player.getHp() * 4 <= player.getMaxHp())
                ? (float) (0.14 + 0.14 * pulse)
                : 0f;
        float alpha = Math.max(infectionAlpha, lowHpAlpha);
        if (alpha <= 0.01f) {
            return;
        }

        Graphics2D vig = (Graphics2D) g2.create();
        try {
            vig.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(0.75f, alpha)));
            if (redVignetteImage != null) {
                vig.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                vig.drawImage(redVignetteImage, 0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, null);
            } else {
                int edge = 48;
                Color outer = new Color(160, 28, 24, 180);
                Color clear = new Color(160, 28, 24, 0);
                vig.setPaint(new GradientPaint(0, 0, outer, 0, edge, clear));
                vig.fillRect(0, 0, MainGame.WINDOW_WIDTH, edge);
                vig.setPaint(new GradientPaint(0, MainGame.WINDOW_HEIGHT, outer, 0, MainGame.WINDOW_HEIGHT - edge, clear));
                vig.fillRect(0, MainGame.WINDOW_HEIGHT - edge, MainGame.WINDOW_WIDTH, edge);
            }
        } finally {
            vig.dispose();
        }
    }

    private int renderTopLeftTelemetry(Graphics2D g2, Player player, WorldMap worldMap, FloorMechanic mechanic) {
        int x = 18;
        int cursorY = 16;
        int panelW = 204;

        // 1. Vitals Block: HP, Armor, [Q] Dash
        int vitalsH = 56;
        boolean lowHp = player.getMaxHp() > 0 && player.getHp() * 4 <= player.getMaxHp();
        g2.setColor(HudTheme.OSD_SCRIM_LIGHT);
        g2.fillRect(x, cursorY, panelW, vitalsH);
        g2.setColor(lowHp ? HudTheme.OSD_DANGER : HudTheme.OSD_BRACKET);
        g2.fillRect(x, cursorY, 2, vitalsH);
        // Subtle right corner ticks
        g2.setColor(HudTheme.OSD_BRACKET_FAINT);
        g2.fillRect(x + panelW - 5, cursorY, 5, 1);
        g2.fillRect(x + panelW - 1, cursorY, 1, 5);
        g2.fillRect(x + panelW - 5, cursorY + vitalsH - 1, 5, 1);
        g2.fillRect(x + panelW - 1, cursorY + vitalsH - 5, 1, 5);

        int innerX = x + 8;
        int barX = innerX + 20;
        int barW = 112;

        // Row 1: HP
        int hpY = cursorY + 6;
        HudTheme.drawPixelSpriteFit(g2, heartImage, innerX - 2, hpY - 2, 18, 18, 1f);
        double hpRatio = player.getMaxHp() <= 0 ? 0.0 : (double) player.getHp() / player.getMaxHp();
        Color hpColor = lowHp ? HudTheme.OSD_DANGER : new Color(188, 52, 46);
        HudTheme.drawSegmentedBar(g2, barX, hpY + 3, barW, 9, hpRatio, hpColor, HudTheme.OSD_TRACK, 10);
        g2.setFont(HudTheme.OSD_BODY);
        String hpText = player.getHp() + "/" + player.getMaxHp();
        int hpTextW = g2.getFontMetrics().stringWidth(hpText);
        HudTheme.drawOsdText(g2, hpText, x + panelW - 8 - hpTextW, hpY + 12,
                lowHp ? HudTheme.OSD_DANGER : HudTheme.OSD_INK);

        // Row 2: Armor
        int armY = cursorY + 24;
        HudTheme.drawPixelSpriteFit(g2, armorImage, innerX - 2, armY - 2, 18, 18, player.getArmor() > 0 ? 1f : 0.45f);
        double armRatio = (double) player.getArmor() / Player.MAX_ARMOR;
        HudTheme.drawSegmentedBar(g2, barX, armY + 4, barW, 7, armRatio, HudTheme.OSD_ARMOR, HudTheme.OSD_TRACK, 10);
        g2.setFont(HudTheme.OSD_BODY);
        String armText = Integer.toString(player.getArmor());
        int armTextW = g2.getFontMetrics().stringWidth(armText);
        HudTheme.drawOsdText(g2, armText, x + panelW - 8 - armTextW, armY + 12,
                player.getArmor() > 0 ? HudTheme.OSD_ARMOR : HudTheme.OSD_DIM);

        // Row 3: [Q] Dash
        int dashY = cursorY + 41;
        double dashProgress = player.getDashCooldownProgress();
        boolean dashReady = dashProgress >= 1.0;
        HudTheme.drawKeycap(g2, "Q", innerX, dashY - 1, 12, dashReady);
        HudTheme.drawSegmentedBar(g2, barX, dashY + 3, barW, 4, dashProgress,
                dashReady ? HudTheme.OSD_AMBER : HudTheme.OSD_STEEL, HudTheme.OSD_TRACK, 4);
        g2.setFont(HudTheme.OSD_TINY);
        String dashLabel = dashReady ? "SẴN SÀNG" : "HỒI";
        int dashW = g2.getFontMetrics().stringWidth(dashLabel);
        HudTheme.drawOsdText(g2, dashLabel, x + panelW - 8 - dashW, dashY + 9,
                dashReady ? HudTheme.OSD_AMBER : HudTheme.OSD_DIM);

        cursorY += vitalsH + 7;

        // 2. Floor Objective Block
        if (mechanic instanceof PipeDreamMechanic) {
            cursorY = renderInfectionTelemetry(g2, x, cursorY, panelW, player.getInfection());
            if (worldMap != null) {
                cursorY = renderStandardKeysTelemetry(g2, x, cursorY, panelW, worldMap);
            }
        } else if (mechanic instanceof ExperimentController experiment) {
            cursorY = renderExperimentTelemetry(g2, x, cursorY, panelW, experiment);
        } else if (worldMap != null) {
            cursorY = renderStandardKeysTelemetry(g2, x, cursorY, panelW, worldMap);
        }

        return cursorY;
    }

    private int renderInfectionTelemetry(Graphics2D g2, int x, int y, int panelW, int infection) {
        int h = 36;
        Color levelColor = infection >= 90 ? HudTheme.OSD_TOXIN_HIGH
                : infection >= 70 ? HudTheme.OSD_TOXIN_MID : HudTheme.OSD_TOXIN_LOW;
        boolean critical = infection >= 100;
        boolean blinkOn = (System.currentTimeMillis() / 360L) % 2 == 0;

        g2.setColor(HudTheme.OSD_SCRIM_LIGHT);
        g2.fillRect(x, y, panelW, h);
        g2.setColor(levelColor);
        g2.fillRect(x, y, 2, h);

        g2.setFont(HudTheme.OSD_SMALL);
        String label = critical && blinkOn ? "● NGUY KỊCH" : "LÂY NHIỄM";
        HudTheme.drawOsdText(g2, label, x + 8, y + 15, critical ? HudTheme.OSD_DANGER : HudTheme.OSD_INK);

        g2.setFont(HudTheme.OSD_BODY);
        String pct = infection + "%";
        int pctW = g2.getFontMetrics().stringWidth(pct);
        HudTheme.drawOsdText(g2, pct, x + panelW - 8 - pctW, y + 15, levelColor);

        HudTheme.drawSegmentedBar(g2, x + 8, y + 22, panelW - 16, 7, infection / 100.0,
                levelColor, HudTheme.OSD_TRACK, 4);
        return y + h + 6;
    }

    private int renderStandardKeysTelemetry(Graphics2D g2, int x, int y, int panelW, WorldMap worldMap) {
        int h = 26;
        int collected = worldMap.getKeysCollected();
        int required = worldMap.getKeysRequired();
        boolean unlocked = worldMap.isBossRoomUnlocked() || collected >= required;

        g2.setColor(HudTheme.OSD_SCRIM_LIGHT);
        g2.fillRect(x, y, panelW, h);
        g2.setColor(unlocked ? HudTheme.OSD_AMBER : HudTheme.OSD_BRACKET);
        g2.fillRect(x, y, 2, h);

        boolean isFloor2 = worldMap.getFloorLevel() == 2;
        BufferedImage keyIcon = isFloor2 ? floor2KeyIcon : floor1KeyIcon;
        HudTheme.drawPixelSpriteFit(g2, keyIcon, x + 8, y + 6, 14, 14, 1f);

        g2.setFont(HudTheme.OSD_SMALL);
        if (unlocked) {
            HudTheme.drawOsdText(g2, "CỬA BOSS ĐÃ MỞ", x + 28, y + 17, HudTheme.OSD_AMBER);
        } else {
            String title = isFloor2 ? "CHÌA KHÓA" : "THẺ KHÓA";
            HudTheme.drawOsdText(g2, title, x + 28, y + 17, HudTheme.OSD_INK);

            g2.setFont(HudTheme.OSD_BODY);
            String countStr = collected + "/" + required;
            int countW = g2.getFontMetrics().stringWidth(countStr);
            HudTheme.drawOsdText(g2, countStr, x + panelW - 8 - countW, y + 17, HudTheme.OSD_INK);

            int pipSize = 8;
            int pipGap = 4;
            int totalPipsW = required * pipSize + Math.max(0, required - 1) * pipGap;
            int pipStartX = x + panelW - 14 - countW - totalPipsW;
            int pipY = y + 9;
            for (int i = 0; i < required; i++) {
                int px = pipStartX + i * (pipSize + pipGap);
                if (i < collected) {
                    g2.setColor(HudTheme.OSD_AMBER);
                    g2.fillRect(px, pipY, pipSize, pipSize);
                } else {
                    g2.setColor(HudTheme.OSD_TRACK);
                    g2.fillRect(px, pipY, pipSize, pipSize);
                    g2.setColor(HudTheme.OSD_TRACK_BORDER);
                    g2.drawRect(px, pipY, pipSize - 1, pipSize - 1);
                }
            }
        }
        return y + h + 6;
    }

    private int renderExperimentTelemetry(Graphics2D g2, int x, int y, int panelW, ExperimentController experiment) {
        int h = 42;
        int inserted = experiment.getKeysInserted();
        int required = experiment.getKeysRequired();
        boolean unlocked = experiment.getTerminal().isUnlocked();
        boolean carrying = experiment.isCarryingKey();

        g2.setColor(HudTheme.OSD_SCRIM_LIGHT);
        g2.fillRect(x, y, panelW, h);
        g2.setColor(unlocked ? HudTheme.OSD_AMBER : HudTheme.OSD_LAB);
        g2.fillRect(x, y, 2, h);

        // Row 1: Terminal chip insertion progress
        HudTheme.drawPixelSpriteFit(g2, floor3KeyIcon, x + 8, y + 5, 14, 14, 1f);
        g2.setFont(HudTheme.OSD_SMALL);
        HudTheme.drawOsdText(g2, "CỔNG THOÁT", x + 26, y + 16, unlocked ? HudTheme.OSD_AMBER : HudTheme.OSD_INK);

        g2.setFont(HudTheme.OSD_BODY);
        String countStr = inserted + "/" + required;
        int countW = g2.getFontMetrics().stringWidth(countStr);
        HudTheme.drawOsdText(g2, countStr, x + panelW - 8 - countW, y + 16,
                unlocked ? HudTheme.OSD_AMBER : HudTheme.OSD_LAB);

        int pipSize = 7;
        int pipGap = 3;
        int totalPipsW = required * pipSize + Math.max(0, required - 1) * pipGap;
        int pipStartX = x + panelW - 14 - countW - totalPipsW;
        int pipY = y + 8;
        for (int i = 0; i < required; i++) {
            int px = pipStartX + i * (pipSize + pipGap);
            if (i < inserted) {
                g2.setColor(unlocked ? HudTheme.OSD_AMBER : HudTheme.OSD_LAB);
                g2.fillRect(px, pipY, pipSize, pipSize);
            } else {
                g2.setColor(HudTheme.OSD_TRACK);
                g2.fillRect(px, pipY, pipSize, pipSize);
                g2.setColor(HudTheme.OSD_TRACK_BORDER);
                g2.drawRect(px, pipY, pipSize - 1, pipSize - 1);
            }
        }

        // Row 2: Key carry status
        g2.setFont(HudTheme.OSD_SMALL);
        String carryText = unlocked ? "● ĐÃ MỞ KHÓA LỐI RA"
                : (carrying ? "● ĐANG MANG CHÌA" : "○ CHƯA CÓ CHÌA");
        Color carryColor = unlocked ? HudTheme.OSD_AMBER
                : (carrying ? HudTheme.OSD_AMBER : HudTheme.OSD_MUTED);
        HudTheme.drawOsdText(g2, carryText, x + 8, y + 34, carryColor);

        return y + h + 6;
    }

    private void renderLiquidPainBuff(Graphics2D g2, Player player, int y) {
        int x = 18;
        int seconds = player.getDamageReductionRemainingSeconds();
        int pct = (int) Math.round((1.0 - player.getDamageTakenMultiplier()) * 100.0);
        String text = "-" + pct + "% ST · " + seconds + "s";

        g2.setFont(HudTheme.OSD_SMALL);
        FontMetrics fm = g2.getFontMetrics();
        int width = 26 + fm.stringWidth(text) + 10;
        int height = 22;

        g2.setColor(HudTheme.OSD_SCRIM_LIGHT);
        g2.fillRect(x, y, width, height);
        g2.setColor(HudTheme.OSD_BUFF);
        g2.fillRect(x, y, 2, height);

        BufferedImage icon = roomRenderer.getCachedImage(LiquidPain.SPRITE_PATH);
        HudTheme.drawPixelSpriteFit(g2, icon, x + 7, y + 3, 12, 16, 1f);
        HudTheme.drawOsdText(g2, text, x + 24, y + 15, HudTheme.OSD_BUFF);
    }

    private void renderTopCenterBanner(Graphics2D g2, Player player, Room room,
                                       WorldMap worldMap, FloorMechanic mechanic) {
        // Priority 1: Floor 1 Darkness / Flicker telemetry
        if (worldMap != null && mechanic instanceof DarknessController darkness
                && darkness.applies(worldMap.getFloorLevel(), room)) {
            DarknessState state = darkness.getState();
            if (state == DarknessState.WARNING || state == DarknessState.DARKNESS) {
                boolean blink = (System.currentTimeMillis() / 320L) % 2 == 0;
                String text;
                Color accent;
                if (state == DarknessState.WARNING) {
                    text = "▲ ĐIỆN ÁP BẤT ỔN — TÌM VÙNG SÁNG";
                    accent = blink ? HudTheme.OSD_AMBER : new Color(204, 152, 68);
                } else if (player != null && darkness.isPlayerSafe(room, player)) {
                    text = "● MẤT ĐIỆN — TRONG VÙNG SÁNG";
                    accent = HudTheme.OSD_AMBER;
                } else {
                    text = "▲ MẤT ĐIỆN — VÀO VÙNG SÁNG NGAY";
                    accent = blink ? HudTheme.OSD_DANGER : new Color(186, 52, 46);
                }
                drawTopCenterStrip(g2, text, accent, darkness.getStateRemainingRatio());
                return;
            }
        }

        // Priority 2: Floor 3 Special Room Locator
        if (mechanic instanceof ExperimentController experiment && room != null) {
            if (room == experiment.getSpecimenRoom()) {
                drawTopCenterStrip(g2, "PHÒNG VẬT MẪU", HudTheme.OSD_LAB, -1.0);
            } else if (room == experiment.getExitRoom()) {
                boolean unlocked = experiment.getTerminal().isUnlocked();
                drawTopCenterStrip(g2, unlocked ? "CỔNG THOÁT ĐÃ MỞ" : "PHÒNG THOÁT HIỂM",
                        unlocked ? HudTheme.OSD_AMBER : HudTheme.OSD_LAB, -1.0);
            }
        }
    }

    private static void drawTopCenterStrip(Graphics2D g2, String text, Color accent, double drainRatio) {
        g2.setFont(HudTheme.OSD_BODY);
        FontMetrics fm = g2.getFontMetrics();
        int padX = 14;
        int w = fm.stringWidth(text) + padX * 2;
        int h = drainRatio >= 0.0 ? 28 : 24;
        int x = (MainGame.WINDOW_WIDTH - w) / 2;
        int y = 14;

        g2.setColor(HudTheme.OSD_SCRIM_DARK);
        g2.fillRect(x, y, w, h);
        HudTheme.drawSideBrackets(g2, x, y, w, h, 6, accent);
        HudTheme.drawOsdText(g2, text, x + padX, y + 16, accent);

        if (drainRatio >= 0.0) {
            int trackX = x + 6;
            int trackW = w - 12;
            int trackY = y + h - 5;
            g2.setColor(HudTheme.OSD_TRACK);
            g2.fillRect(trackX, trackY, trackW, 2);
            int fillW = (int) Math.round(trackW * Math.max(0.0, Math.min(1.0, drainRatio)));
            if (fillW > 0) {
                g2.setColor(accent);
                g2.fillRect(trackX, trackY, fillW, 2);
            }
        }
    }

    private void renderFloorTagAndMiniMap(Graphics2D g2, WorldMap worldMap) {
        int frameW = MINIMAP_W + MINIMAP_PAD * 2;
        int frameH = MINIMAP_H + MINIMAP_PAD * 2;
        int frameX = MainGame.WINDOW_WIDTH - MINIMAP_RIGHT_MARGIN - frameW;
        int frameY = MINIMAP_TOP_Y;
        int startX = frameX + MINIMAP_PAD;
        int startY = frameY + MINIMAP_PAD;

        // Camcorder floor telemetry tag right-aligned above minimap
        String floorLabel = switch (worldMap.getTheme()) {
            case LEVEL_0_LOBBY -> "TẦNG 0 · HÀNH LANG";
            case LEVEL_2_PIPEDREAM -> "TẦNG 2 · ĐƯỜNG ỐNG";
            case LEVEL_3_OFFICE -> "TẦNG 3 · VĂN PHÒNG";
        };
        g2.setFont(HudTheme.OSD_TINY);
        FontMetrics fm = g2.getFontMetrics();
        int labelW = fm.stringWidth(floorLabel);
        int textX = frameX + frameW - labelW;
        int textY = frameY - 8;
        boolean recOn = (System.currentTimeMillis() / 750L) % 2 == 0;
        if (recOn) {
            g2.setColor(HudTheme.OSD_DANGER);
            g2.fillRect(textX - 10, textY - 7, 5, 5);
        } else {
            g2.setColor(HudTheme.OSD_DIM);
            g2.drawRect(textX - 10, textY - 7, 4, 4);
        }
        HudTheme.drawOsdText(g2, floorLabel, textX, textY, HudTheme.OSD_MUTED);

        // Minimap scrim + corner brackets
        g2.setColor(HudTheme.OSD_SCRIM);
        g2.fillRect(frameX, frameY, frameW, frameH);
        HudTheme.drawCornerBrackets(g2, frameX, frameY, frameW, frameH, 8, HudTheme.OSD_BRACKET);

        Room currentRoom = worldMap.getCurrentRoom();
        Room terminalRoom = worldMap.getMechanic() instanceof ExperimentController experiment
                ? experiment.getExitRoom() : null;

        // 1. Doorway corridor bridges between visible connected rooms
        for (int gx = 0; gx < MINIMAP_GRID; gx++) {
            for (int gy = 0; gy < MINIMAP_GRID; gy++) {
                Room room = worldMap.getRoom(gx, gy);
                if (!isMapRoomVisible(worldMap, room, gx, gy)) {
                    continue;
                }
                int x = startX + gx * (MINIMAP_CELL + MINIMAP_GAP);
                int y = startY + gy * (MINIMAP_CELL + MINIMAP_GAP);

                Room east = worldMap.getRoom(gx + 1, gy);
                if (room.hasDoor(Direction.EAST) && isMapRoomVisible(worldMap, east, gx + 1, gy)) {
                    boolean activeLink = room == currentRoom || east == currentRoom;
                    g2.setColor(activeLink ? new Color(226, 180, 89, 170) : new Color(165, 160, 145, 120));
                    g2.fillRect(x + MINIMAP_CELL, y + MINIMAP_CELL / 2 - 1, MINIMAP_GAP, 2);
                }

                Room south = worldMap.getRoom(gx, gy + 1);
                if (room.hasDoor(Direction.SOUTH) && isMapRoomVisible(worldMap, south, gx, gy + 1)) {
                    boolean activeLink = room == currentRoom || south == currentRoom;
                    g2.setColor(activeLink ? new Color(226, 180, 89, 170) : new Color(165, 160, 145, 120));
                    g2.fillRect(x + MINIMAP_CELL / 2 - 1, y + MINIMAP_CELL, 2, MINIMAP_GAP);
                }
            }
        }

        // 2. Crisp room cells & markers
        for (int gx = 0; gx < MINIMAP_GRID; gx++) {
            for (int gy = 0; gy < MINIMAP_GRID; gy++) {
                Room room = worldMap.getRoom(gx, gy);
                if (!isMapRoomVisible(worldMap, room, gx, gy)) {
                    continue;
                }
                int x = startX + gx * (MINIMAP_CELL + MINIMAP_GAP);
                int y = startY + gy * (MINIMAP_CELL + MINIMAP_GAP);

                if (room == currentRoom) {
                    g2.setColor(HudTheme.OSD_AMBER);
                    g2.fillRect(x, y, MINIMAP_CELL, MINIMAP_CELL);
                    g2.setColor(new Color(255, 244, 210, 220));
                    g2.drawRect(x, y, MINIMAP_CELL - 1, MINIMAP_CELL - 1);
                } else if (room.isVisited()) {
                    g2.setColor(new Color(165, 160, 145, 135));
                    g2.fillRect(x, y, MINIMAP_CELL, MINIMAP_CELL);
                } else {
                    g2.setColor(new Color(25, 24, 22, 130));
                    g2.fillRect(x, y, MINIMAP_CELL, MINIMAP_CELL);
                    g2.setColor(new Color(130, 126, 114, 140));
                    g2.drawRect(x, y, MINIMAP_CELL - 1, MINIMAP_CELL - 1);
                }

                if (room.getRoomType() == Room.RoomType.BOSS) {
                    g2.setColor(new Color(18, 8, 8, 220));
                    g2.fillRect(x + 2, y + 2, 7, 7);
                    g2.setColor(HudTheme.OSD_DANGER);
                    g2.fillRect(x + 3, y + 3, 5, 5);
                } else if (room.getRoomType() == Room.RoomType.SPAWN) {
                    g2.setColor(new Color(18, 16, 12, 200));
                    g2.fillRect(x + 3, y + 3, 5, 5);
                    g2.setColor(HudTheme.OSD_INK);
                    g2.fillRect(x + 4, y + 4, 3, 3);
                }

                if (room == terminalRoom) {
                    drawTerminalMapMarker(g2, x, y);
                }
            }
        }
    }

    private static boolean isMapRoomVisible(WorldMap worldMap, Room room, int gx, int gy) {
        return room != null && (room.isVisited() || worldMap.hasVisitedNeighbor(gx, gy));
    }

    private static void drawTerminalMapMarker(Graphics2D g2, int x, int y) {
        Graphics2D sub = (Graphics2D) g2.create();
        try {
            sub.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Path2D check = new Path2D.Double();
            check.moveTo(x + 2.2, y + 5.6);
            check.lineTo(x + 4.6, y + 8.0);
            check.lineTo(x + 8.8, y + 3.0);
            sub.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            sub.setColor(new Color(10, 18, 20, 220));
            sub.draw(check);
            sub.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            sub.setColor(HudTheme.OSD_LAB);
            sub.draw(check);
        } finally {
            sub.dispose();
        }
    }

    private boolean renderBossHealthBar(Graphics2D g2, Room room) {
        if (room == null || room.getRoomType() != Room.RoomType.BOSS) {
            return false;
        }
        Boss activeBoss = null;
        BossEncounterMember boss2Member = null;
        int encounterHp = 0;
        int encounterMaxHp = 0;
        for (Enemy enemy : room.getEnemies()) {
            if (enemy instanceof BossEncounterMember member && !member.isDead()) {
                if (boss2Member == null || member.isHealthBarEnraged()) {
                    boss2Member = member;
                }
                encounterHp += member.getHp();
                encounterMaxHp += member.getMaxHp();
            } else if (enemy instanceof Boss boss && !boss.isDead() && activeBoss == null) {
                activeBoss = boss;
            }
        }
        if (boss2Member == null && activeBoss == null) {
            return false;
        }

        int hp = boss2Member != null ? encounterHp : activeBoss.getHp();
        int maxHp = boss2Member != null ? encounterMaxHp : activeBoss.getMaxHp();
        String title = boss2Member != null ? boss2Member.getHealthBarTitle() : activeBoss.getHealthBarTitle();
        boolean enraged = boss2Member != null ? boss2Member.isHealthBarEnraged() : activeBoss.isHealthBarEnraged();
        double splitRatio = boss2Member != null
                ? boss2Member.getHealthBarMarkerRatio()
                : activeBoss.getHealthBarMarkerRatio();

        int barW = 440;
        int barH = 12;
        int bx = (MainGame.WINDOW_WIDTH - barW) / 2;
        int by = MainGame.WINDOW_HEIGHT - 34;

        int boxX = bx - 12;
        int boxY = by - 24;
        int boxW = barW + 24;
        int boxH = barH + 32;

        g2.setColor(HudTheme.OSD_SCRIM_DARK);
        g2.fillRect(boxX, boxY, boxW, boxH);

        boolean pulse = (System.currentTimeMillis() / 220L) % 2 == 0;
        Color bracketColor = enraged
                ? (pulse ? HudTheme.OSD_DANGER : new Color(217, 120, 56))
                : HudTheme.OSD_BRACKET;
        HudTheme.drawSideBrackets(g2, boxX, boxY, boxW, boxH, 7, bracketColor);

        g2.setFont(HudTheme.OSD_TITLE);
        HudTheme.drawOsdText(g2, title, bx, by - 7,
                enraged ? new Color(246, 178, 128) : HudTheme.OSD_INK);

        g2.setFont(HudTheme.OSD_BODY);
        String hpText = hp + " / " + maxHp;
        int hpW = g2.getFontMetrics().stringWidth(hpText);
        HudTheme.drawOsdText(g2, hpText, bx + barW - hpW, by - 7, HudTheme.OSD_MUTED);

        double ratio = Math.max(0.0, Math.min(1.0, hp / (double) Math.max(1, maxHp)));
        Color fillColor = enraged ? new Color(224, 102, 48) : new Color(188, 52, 46);
        HudTheme.drawSegmentedBar(g2, bx, by, barW, barH, ratio, fillColor, HudTheme.OSD_TRACK, 20);

        if (splitRatio > 0.0 && splitRatio < 1.0) {
            int splitX = bx + (int) Math.round(barW * splitRatio);
            g2.setColor(HudTheme.OSD_INK);
            g2.fillRect(splitX - 1, by - 2, 2, barH + 4);
        }

        return true;
    }

    private void renderInteractionPrompt(Graphics2D g2, Player player, Room room, WorldMap worldMap,
                                         FloorMechanic mechanic, boolean bossBarVisible) {
        Rectangle playerBounds = player.getMovementBounds();
        String noteId = room.findNearbyEnemyNote(playerBounds);
        boolean nearBossDoor = worldMap != null && worldMap.isNearLockedBossDoor(playerBounds);
        String mechanicPrompt = mechanic.getInteractionPrompt(worldMap, room, playerBounds);

        String text = null;
        boolean actionable = true;
        if (mechanicPrompt != null) {
            text = mechanicPrompt;
            actionable = !(mechanic instanceof ExperimentController exp && !exp.isCarryingKey());
        } else if (EnemyNote.exists(noteId)) {
            EnemyNote note = EnemyNote.find(noteId);
            text = (note != null && note.hasImage()) ? "Đọc hồ sơ" : "Đọc ghi chú";
        } else {
            Pickup pickup = room.findNearestPickup(playerBounds);
            String pickupPrompt = mechanic.getPickupPrompt(pickup);
            if (pickupPrompt != null) {
                text = pickupPrompt;
                actionable = !(mechanic instanceof ExperimentController exp
                        && exp.isCarryingKey() && pickup instanceof Floor3KeyPickup);
            } else if (nearBossDoor && !mechanic.handlesKeyProgression()) {
                text = "Cần đủ " + worldMap.getKeysRequired() + " chìa khóa";
                actionable = false;
            }
        }

        if (text == null || text.isEmpty()) {
            return;
        }

        g2.setFont(HudTheme.OSD_BODY);
        FontMetrics fm = g2.getFontMetrics();
        int height = 26;
        int keyW = actionable ? 20 : 18;
        int padX = 10;
        int gap = 8;
        int width = padX + keyW + gap + fm.stringWidth(text) + padX;
        int x = (MainGame.WINDOW_WIDTH - width) / 2;
        int y = bossBarVisible ? (MainGame.WINDOW_HEIGHT - 96) : (MainGame.WINDOW_HEIGHT - height - 20);

        g2.setColor(HudTheme.OSD_SCRIM_DARK);
        g2.fillRect(x, y, width, height);
        HudTheme.drawSideBrackets(g2, x, y, width, height, 5,
                actionable ? HudTheme.OSD_AMBER : HudTheme.OSD_MUTED);

        int drawnKeyW = HudTheme.drawKeycap(g2, actionable ? "E" : "!", x + padX, y + 4, 18, actionable);
        int textBaseline = y + (height - fm.getHeight()) / 2 + fm.getAscent();
        HudTheme.drawOsdText(g2, text, x + padX + drawnKeyW + gap, textBaseline,
                actionable ? HudTheme.OSD_INK : HudTheme.OSD_AMBER);
    }

    void renderInventory(Graphics2D g2, Player player, Weapon[] slots, int waterCount) {
        Graphics2D bar = (Graphics2D) g2.create();
        try {
            bar.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            bar.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int baseX = 18;
            int baseY = MainGame.WINDOW_HEIGHT - 56;
            int slotW = 58;
            int slotH = 42;
            int gap = 5;

            // Active firearm ammo & reload telemetry strip directly above the dock
            if (player != null && player.getCurrentWeapon() instanceof Firearm activeFirearm) {
                renderActiveAmmoStrip(bar, activeFirearm, baseX, baseY - 22);
            }

            // 3 Weapon Slots
            int x = baseX;
            for (int i = 0; i < 3; i++) {
                Weapon weapon = (slots != null && i < slots.length) ? slots[i] : null;
                boolean active = weapon != null && player != null && player.getCurrentWeapon() == weapon;
                String status = weapon instanceof Firearm firearm
                        ? firearm.getAmmo() + "/" + firearm.getReserveAmmo()
                        : (weapon == null ? "–" : "∞");
                BufferedImage icon = iconForWeapon(weapon);
                double reloadProg = (active && weapon instanceof Firearm f && f.isReloading())
                        ? f.getReloadProgress() : -1.0;

                drawLoadoutSlot(bar, x, baseY, slotW, slotH, Integer.toString(i + 1),
                        icon, status, weapon != null, active, reloadProg);
                x += slotW + gap;
            }

            // [F] Almond Water Slot after a small tactile spacer
            x += 4;
            drawLoadoutSlot(bar, x, baseY, slotW, slotH, "F",
                    almondWaterIcon, waterCount > 0 ? "×" + waterCount : "0",
                    waterCount > 0, false, -1.0);
        } finally {
            bar.dispose();
        }
    }

    private void renderActiveAmmoStrip(Graphics2D g2, Firearm firearm, int x, int y) {
        boolean reloading = firearm.isReloading();
        boolean emptyMag = firearm.getAmmo() == 0;
        String ammoText = firearm.getAmmo() + " / " + firearm.getReserveAmmo();

        g2.setFont(HudTheme.OSD_BODY);
        FontMetrics fm = g2.getFontMetrics();
        int textW = fm.stringWidth(ammoText);

        HudTheme.drawPixelSpriteFit(g2, bulletImage, x - 3, y - 4, 24, 24, 1f);
        Color ammoColor = reloading || emptyMag ? HudTheme.OSD_AMBER : HudTheme.OSD_INK;
        HudTheme.drawOsdText(g2, ammoText, x + 22, y + 13, ammoColor);

        if (reloading) {
            int labelX = x + 28 + textW;
            g2.setFont(HudTheme.OSD_TINY);
            HudTheme.drawOsdText(g2, "NẠP ĐẠN", labelX, y + 12, HudTheme.OSD_AMBER);
            int barX = labelX + g2.getFontMetrics().stringWidth("NẠP ĐẠN") + 6;
            HudTheme.drawSegmentedBar(g2, barX, y + 5, 62, 6,
                    firearm.getReloadProgress(), HudTheme.OSD_AMBER, HudTheme.OSD_TRACK, 5);
        } else if (emptyMag && firearm.getReserveAmmo() > 0) {
            boolean blink = (System.currentTimeMillis() / 320L) % 2 == 0;
            if (blink) {
                g2.setFont(HudTheme.OSD_TINY);
                HudTheme.drawOsdText(g2, "[R] NẠP ĐẠN", x + 28 + textW, y + 12, HudTheme.OSD_AMBER);
            }
        }
    }

    private BufferedImage iconForWeapon(Weapon weapon) {
        if (weapon instanceof Ak47) return ak47Icon;
        if (weapon instanceof Shotgun) return shotgunIcon;
        if (weapon instanceof Pistol) return pistolIcon;
        if (weapon instanceof Bat) return batIcon;
        return null;
    }

    private static void drawLoadoutSlot(Graphics2D g2, int x, int baseY, int w, int h, String keyLabel,
                                        BufferedImage icon, String countText, boolean owned,
                                        boolean active, double reloadProgress) {
        int y = active ? baseY - 3 : baseY;

        g2.setColor(active ? HudTheme.OSD_SCRIM_DARK : HudTheme.OSD_SCRIM);
        g2.fillRect(x, y, w, h);

        if (active) {
            g2.setColor(HudTheme.OSD_AMBER);
            g2.fillRect(x, y, w, 2);
            HudTheme.drawCornerBrackets(g2, x, y, w, h, 7, HudTheme.OSD_AMBER);
        } else {
            g2.setColor(new Color(110, 104, 92, 110));
            g2.drawRect(x, y, w - 1, h - 1);
        }

        // Key index top-left
        g2.setFont(HudTheme.OSD_TINY);
        HudTheme.drawOsdText(g2, keyLabel, x + 5, y + 12, active ? HudTheme.OSD_AMBER : HudTheme.OSD_MUTED);

        // Centered weapon / item sprite
        if (icon != null) {
            HudTheme.drawPixelSpriteFit(g2, icon, x + 8, y + 7, w - 16, h - 18, owned ? 1f : 0.25f);
        }

        // Bottom-right count
        g2.setFont(HudTheme.OSD_TINY);
        int cw = g2.getFontMetrics().stringWidth(countText);
        HudTheme.drawOsdText(g2, countText, x + w - 5 - cw, y + h - 5,
                owned ? HudTheme.OSD_INK : HudTheme.OSD_DIM);

        if (reloadProgress >= 0.0) {
            int fillW = (int) Math.round(w * Math.max(0.0, Math.min(1.0, reloadProgress)));
            g2.setColor(HudTheme.OSD_TRACK);
            g2.fillRect(x, y + h - 2, w, 2);
            g2.setColor(HudTheme.OSD_AMBER);
            g2.fillRect(x, y + h - 2, fillW, 2);
        }
    }

    void renderEnemyNote(Graphics2D g2, EnemyNote note) {
        if (note == null) {
            return;
        }
        Graphics2D overlay = (Graphics2D) g2.create();
        try {
            overlay.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            overlay.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            overlay.setColor(new Color(6, 6, 5, 196));
            overlay.fillRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);

            if (note.hasImage()) {
                renderEntityDossier(overlay, note);
            } else {
                renderPaperFieldNote(overlay, note);
            }
        } finally {
            overlay.dispose();
        }
    }

    private void renderPaperFieldNote(Graphics2D g2, EnemyNote note) {
        int width = 560;
        int padX = 32;
        int maxTextW = width - padX * 2;
        int fold = 22;

        g2.setFont(HudTheme.NOTE_BODY);
        FontMetrics bodyFm = g2.getFontMetrics();
        List<String> lines = HudTheme.wrapLines(bodyFm, note.body(), maxTextW);

        int lineStep = 25;
        int headerH = 92;
        int footerH = 44;
        int height = Math.max(210, Math.min(MainGame.WINDOW_HEIGHT - 64,
                headerH + lines.size() * lineStep + footerH));
        int x = (MainGame.WINDOW_WIDTH - width) / 2;
        int y = (MainGame.WINDOW_HEIGHT - height) / 2;

        // Soft drop shadow
        g2.setColor(new Color(0, 0, 0, 125));
        g2.fillRect(x + 5, y + 7, width, height);

        // Paper polygon with dog-eared top-right corner
        Polygon sheet = new Polygon(
                new int[]{x, x + width - fold, x + width, x + width, x},
                new int[]{y, y, y + fold, y + height, y + height},
                5
        );
        g2.setPaint(new GradientPaint(x, y, HudTheme.PAPER_TOP, x, y + height, HudTheme.PAPER_BOTTOM));
        g2.fillPolygon(sheet);

        // Faint horizontal memo rules
        g2.setColor(HudTheme.PAPER_RULE);
        for (int ry = y + headerH + 6; ry < y + height - footerH; ry += lineStep) {
            g2.drawLine(x + padX, ry, x + width - padX, ry);
        }

        g2.setColor(HudTheme.PAPER_EDGE);
        g2.drawPolygon(sheet);

        // Dog-ear fold flap
        Polygon flap = new Polygon(
                new int[]{x + width - fold, x + width, x + width - fold},
                new int[]{y, y + fold, y + fold},
                3
        );
        g2.setColor(HudTheme.PAPER_FOLD);
        g2.fillPolygon(flap);
        g2.setColor(HudTheme.PAPER_EDGE);
        g2.drawPolygon(flap);

        // Header tag + Serif title
        g2.setFont(HudTheme.NOTE_META);
        g2.setColor(HudTheme.PAPER_INK_MUTED);
        g2.drawString("GHI CHÚ TÌM THẤY", x + padX, y + 32);

        g2.setFont(HudTheme.NOTE_TITLE);
        g2.setColor(HudTheme.PAPER_INK);
        g2.drawString(note.title(), x + padX, y + 60);

        g2.setColor(new Color(120, 108, 86, 150));
        g2.drawLine(x + padX, y + 74, x + width - padX, y + 74);

        // Body lines
        g2.setFont(HudTheme.NOTE_BODY);
        g2.setColor(HudTheme.PAPER_INK);
        int lineY = y + headerH + 2;
        int maxBodyBottom = y + height - footerH;
        for (String line : lines) {
            if (lineY > maxBodyBottom) {
                break;
            }
            g2.drawString(line, x + padX, lineY);
            lineY += lineStep;
        }

        drawNoteFooter(g2, x + padX, x + width - padX, y + height - 36);
    }

    private void renderEntityDossier(Graphics2D g2, EnemyNote note) {
        int width = 720;
        int padX = 30;
        int portraitBox = 152;
        int textMaxW = width - padX * 2 - portraitBox - 28;

        g2.setFont(HudTheme.NOTE_BODY);
        FontMetrics bodyFm = g2.getFontMetrics();
        List<String> lines = HudTheme.wrapLines(bodyFm, note.body(), textMaxW);

        int lineStep = 24;
        int headerH = 84;
        int footerH = 44;
        int contentH = Math.max(portraitBox + 22, lines.size() * lineStep + 10);
        int height = Math.max(264, Math.min(MainGame.WINDOW_HEIGHT - 72, headerH + contentH + footerH));
        int x = (MainGame.WINDOW_WIDTH - width) / 2;
        int y = (MainGame.WINDOW_HEIGHT - height) / 2 + 6;

        // Protruding top-left manila folder tab
        int tabW = 164;
        int tabH = 22;
        g2.setColor(new Color(0, 0, 0, 110));
        g2.fillRect(x + 4, y - tabH + 4, tabW, tabH);
        g2.setColor(HudTheme.MANILA_TAB);
        g2.fillRect(x, y - tabH, tabW, tabH + 1);
        g2.setColor(HudTheme.MANILA_EDGE);
        g2.drawRect(x, y - tabH, tabW, tabH);

        g2.setFont(HudTheme.NOTE_META);
        g2.setColor(HudTheme.PAPER_INK);
        g2.drawString("HỒ SƠ THỰC THỂ", x + 14, y - 6);

        // Folder body shadow + manila sheet
        g2.setColor(new Color(0, 0, 0, 130));
        g2.fillRect(x + 5, y + 7, width, height);
        g2.setPaint(new GradientPaint(x, y, HudTheme.MANILA_TOP, x, y + height, HudTheme.MANILA_BOTTOM));
        g2.fillRect(x, y, width, height);
        g2.setColor(HudTheme.MANILA_EDGE);
        g2.drawRect(x, y, width - 1, height - 1);

        // Folder title & rubber stamp
        g2.setFont(HudTheme.NOTE_TITLE);
        g2.setColor(HudTheme.PAPER_INK);
        g2.drawString(note.title(), x + padX, y + 42);

        String stamp = "MẬT // THỰC THỂ";
        g2.setFont(HudTheme.NOTE_META);
        FontMetrics sfm = g2.getFontMetrics();
        int stampW = sfm.stringWidth(stamp) + 14;
        int stampX = x + width - padX - stampW;
        int stampY = y + 22;
        g2.setColor(HudTheme.PAPER_STAMP);
        g2.drawRect(stampX, stampY, stampW, 20);
        g2.drawString(stamp, stampX + 7, stampY + 14);

        g2.setColor(new Color(120, 102, 74, 175));
        g2.drawLine(x + padX, y + 58, x + width - padX, y + 58);

        // Pinned Polaroid specimen photograph on the right
        BufferedImage portrait = roomRenderer.getCachedImage(note.imagePath());
        int px = x + width - padX - portraitBox;
        int py = y + 76;
        int pH = portraitBox + 14;
        g2.setColor(new Color(0, 0, 0, 85));
        g2.fillRect(px + 3, py + 4, portraitBox, pH);
        g2.setColor(new Color(242, 237, 224));
        g2.fillRect(px, py, portraitBox, pH);
        g2.setColor(new Color(160, 148, 126));
        g2.drawRect(px, py, portraitBox - 1, pH - 1);

        int innerPad = 8;
        int innerSize = portraitBox - innerPad * 2;
        g2.setColor(new Color(24, 22, 19));
        g2.fillRect(px + innerPad, py + innerPad, innerSize, innerSize);
        if (portrait != null) {
            HudTheme.drawPixelSpriteFit(g2, portrait, px + innerPad + 4, py + innerPad + 4,
                    innerSize - 8, innerSize - 8, 1f);
        }

        // Masking-tape strips on top corners of photo
        g2.setColor(new Color(224, 212, 176, 185));
        g2.fillRect(px + 8, py - 4, 26, 8);
        g2.fillRect(px + portraitBox - 34, py - 4, 26, 8);

        // Wrapped briefing text on the left
        g2.setFont(HudTheme.NOTE_BODY);
        g2.setColor(HudTheme.PAPER_INK);
        int lineY = y + headerH + 6;
        int maxBodyBottom = y + height - footerH;
        for (String line : lines) {
            if (lineY > maxBodyBottom) {
                break;
            }
            g2.drawString(line, x + padX, lineY);
            lineY += lineStep;
        }

        drawNoteFooter(g2, x + padX, x + width - padX, y + height - 36);
    }

    private static void drawNoteFooter(Graphics2D g2, int leftX, int rightX, int y) {
        g2.setColor(new Color(120, 108, 86, 130));
        g2.drawLine(leftX, y, rightX, y);

        int keyY = y + 9;
        int w1 = HudTheme.drawKeycap(g2, "E", leftX, keyY, 18, false);
        g2.setFont(HudTheme.NOTE_META);
        g2.setColor(HudTheme.PAPER_INK_MUTED);
        g2.drawString("/", leftX + w1 + 5, keyY + 13);
        int w2 = HudTheme.drawKeycap(g2, "ESC", leftX + w1 + 16, keyY, 18, false);
        g2.setFont(HudTheme.NOTE_META);
        g2.setColor(HudTheme.PAPER_INK_MUTED);
        g2.drawString("Đóng", leftX + w1 + 16 + w2 + 8, keyY + 13);
    }

    void renderMutedBadge(Graphics2D g2) {
        Graphics2D badge = (Graphics2D) g2.create();
        try {
            badge.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            badge.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            String text = "TẮT TIẾNG [M]";
            badge.setFont(HudTheme.OSD_TINY);
            FontMetrics fm = badge.getFontMetrics();
            int padX = 8;
            int boxW = fm.stringWidth(text) + padX * 2;
            int boxH = 20;
            int boxX = MainGame.WINDOW_WIDTH - MINIMAP_RIGHT_MARGIN - boxW;
            int boxY = MINIMAP_BOTTOM_Y + 8;

            badge.setColor(HudTheme.OSD_SCRIM_DARK);
            badge.fillRect(boxX, boxY, boxW, boxH);
            HudTheme.drawSideBrackets(badge, boxX, boxY, boxW, boxH, 4, HudTheme.OSD_DANGER);
            HudTheme.drawOsdText(badge, text, boxX + padX,
                    boxY + (boxH - fm.getHeight()) / 2 + fm.getAscent(), HudTheme.OSD_INK);
        } finally {
            badge.dispose();
        }
    }
}
