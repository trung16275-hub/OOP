package screens.render;

import game.MainGame;
import map.Room;
import map.WorldMap;
import model.combatant.enemy.Enemy;
import model.combatant.enemy.boss.Boss;
import model.combatant.enemy.boss.BossEncounterMember;
import model.floor.FloorMechanic;
import model.floor.experiment.ExperimentController;
import model.floor.pipedream.PipeDreamMechanic;
import model.note.EnemyNote;
import model.pickup.LiquidPain;
import model.pickup.Pickup;
import model.combatant.player.Player;
import model.weapon.Weapon;
import model.weapon.firearm.Firearm;
import screens.assets.AssetLoader;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** Draws the game interface in screen coordinates. */
final class HudRenderer {
    private static final Font INVENTORY_LABEL_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 11);
    private static final Font INVENTORY_COUNT_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 11);
    private static final String[] INVENTORY_LABELS = {"1 Chính", "2 Lục", "3 Bat"};

    private final RoomRenderer roomRenderer;
    private final BufferedImage armorImage;
    private final BufferedImage heartImage;
    private final BufferedImage bulletImage;

    HudRenderer(RoomRenderer roomRenderer) {
        this.roomRenderer = roomRenderer;
        armorImage = AssetLoader.loadImage("/player/informationBar/armor.png");
        heartImage = AssetLoader.loadImage("/player/informationBar/heart.png");
        bulletImage = AssetLoader.loadImage("/player/informationBar/bullet.png");
    }

    void render(Graphics2D g2, Player player, Room room, WorldMap worldMap, FloorMechanic mechanic) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (player != null && !player.isDead()) {
            Rectangle playerBounds = player.getMovementBounds();
            String noteId = room.findNearbyEnemyNote(playerBounds);
            boolean nearBossDoor = worldMap != null && worldMap.isNearLockedBossDoor(playerBounds);
            String mechanicPrompt = mechanic.getInteractionPrompt(worldMap, room, playerBounds);
            if (mechanicPrompt != null) {
                renderPickupPrompt(g2, mechanicPrompt);
            } else if (EnemyNote.exists(noteId)) {
                renderPickupPrompt(g2, "Đọc hồ sơ");
            } else {
                Pickup pickup = room.findNearestPickup(playerBounds);
                String pickupPrompt = mechanic.getPickupPrompt(pickup);
                if (pickupPrompt != null) {
                    renderPickupPrompt(g2, pickupPrompt);
                } else if (nearBossDoor && !mechanic.handlesKeyProgression()) {
                    renderPickupPrompt(g2, "Cần đủ " + worldMap.getKeysRequired() + " chìa khóa");
                }
            }
        }

        if (worldMap != null) {
            renderMiniMap(g2, worldMap);
        }
        if (player != null) {
            if (mechanic instanceof PipeDreamMechanic && player.getInfection() >= 100 && !player.isDead()) {
                renderInfectionWarningBorder(g2);
            }
            renderPlayerStats(g2, player);
            if (mechanic instanceof ExperimentController experiment) {
                renderExperimentHud(g2, experiment, room);
            } else if (worldMap != null) {
                renderFloorProgress(g2, player, worldMap);
            }
            if (player.hasDamageReductionBuff()) {
                renderLiquidPainBuff(g2, player, mechanic);
            }
        }

        renderBossHealthBar(g2, room);
    }

    void renderInventory(Graphics2D g2, Player player, Weapon[] slots, int waterCount) {
        int x = 12;
        int y = MainGame.WINDOW_HEIGHT - 48;
        int slotWidth = 52;
        int waterWidth = 76;
        Graphics2D bar = (Graphics2D) g2.create();
        try {
            bar.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            bar.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            for (int slot = 0; slot < INVENTORY_LABELS.length; slot++) {
                Weapon weapon = slots[slot];
                String status = weapon instanceof Firearm firearm
                        ? firearm.getAmmo() + "/" + firearm.getReserveAmmo()
                        : weapon == null ? "–" : "∞";
                drawInventorySlot(bar, x, y, slotWidth, INVENTORY_LABELS[slot], status,
                        weapon != null, weapon != null && player.getCurrentWeapon() == weapon);
                x += slotWidth + 4;
            }
            drawInventorySlot(bar, x + 4, y, waterWidth, "Nước", Integer.toString(waterCount),
                    waterCount > 0, false);
        } finally {
            bar.dispose();
        }
    }

    private static void drawInventorySlot(Graphics2D bar, int x, int y, int width, String label,
                                          String status, boolean owned, boolean active) {
        bar.setColor(active ? new Color(46, 72, 42, 220) : new Color(24, 22, 20, 195));
        bar.fillRoundRect(x, y, width, 36, 6, 6);
        bar.setColor(active ? new Color(125, 232, 130) : new Color(130, 120, 104, 180));
        bar.drawRoundRect(x, y, width, 36, 6, 6);
        bar.setColor(owned ? Color.WHITE : new Color(155, 150, 145));
        bar.setFont(INVENTORY_LABEL_FONT);
        bar.drawString(label, x + 6, y + 14);
        bar.setFont(INVENTORY_COUNT_FONT);
        bar.drawString(status, x + 6, y + 29);
    }

    private void renderInfectionWarningBorder(Graphics2D g2) {
        double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 220.0);
        int alpha = (int) Math.round(32 + 36 * pulse);
        int thickness = 18;
        Graphics2D border = (Graphics2D) g2.create();
        try {
            border.setColor(new Color(145, 35, 30, alpha));
            border.fillRect(0, 0, MainGame.WINDOW_WIDTH, thickness);
            border.fillRect(0, MainGame.WINDOW_HEIGHT - thickness, MainGame.WINDOW_WIDTH, thickness);
            border.fillRect(0, thickness, thickness, MainGame.WINDOW_HEIGHT - thickness * 2);
            border.fillRect(MainGame.WINDOW_WIDTH - thickness, thickness,
                    thickness, MainGame.WINDOW_HEIGHT - thickness * 2);
        } finally {
            border.dispose();
        }
    }

    private void renderFloorProgress(Graphics2D g2, Player player, WorldMap worldMap) {
        int keyY = 94;
        if (worldMap.getMechanic() instanceof PipeDreamMechanic) {
            renderInfectionMeter(g2, player.getInfection());
            keyY = 148;
        }
        g2.setColor(new Color(20, 26, 18, 200));
        g2.fillRoundRect(10, keyY, 150, 24, 8, 8);
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        g2.setColor(Color.WHITE);
        g2.drawString("Chìa khóa " + worldMap.getKeysCollected() + "/" + worldMap.getKeysRequired(),
                20, keyY + 16);
    }

    private void renderLiquidPainBuff(Graphics2D g2, Player player, FloorMechanic mechanic) {
        int y = mechanic instanceof PipeDreamMechanic ? 178
                : (mechanic instanceof ExperimentController ? 139 : 124);
        int x = 10;
        int seconds = player.getDamageReductionRemainingSeconds();
        int pct = (int) Math.round((1.0 - player.getDamageTakenMultiplier()) * 100.0);
        String text = "-" + pct + "% DMG · " + seconds + "s";

        Graphics2D buff = (Graphics2D) g2.create();
        try {
            buff.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
            FontMetrics fm = buff.getFontMetrics();
            int width = 34 + fm.stringWidth(text) + 12;
            int height = 24;
            buff.setColor(new Color(38, 16, 26, 215));
            buff.fillRoundRect(x, y, width, height, 8, 8);
            buff.setColor(new Color(214, 96, 138, 210));
            buff.drawRoundRect(x, y, width - 1, height - 1, 8, 8);
            BufferedImage icon = roomRenderer.getCachedImage(LiquidPain.SPRITE_PATH);
            if (icon != null) {
                buff.drawImage(icon, x + 8, y + 3, 12, 18, null);
            }
            buff.setColor(new Color(255, 206, 224));
            buff.drawString(text, x + 26, y + 16);
        } finally {
            buff.dispose();
        }
    }

    private static void renderInfectionMeter(Graphics2D g2, int infection) {
        int x = 10;
        int y = 94;
        int width = 204;
        int barX = x + 10;
        int barY = y + 28;
        int barWidth = width - 20;
        int barHeight = 11;
        Color levelColor = infection >= 90 ? new Color(255, 94, 82)
                : infection >= 70 ? new Color(255, 188, 75) : new Color(164, 224, 99);

        g2.setColor(new Color(17, 21, 16, 240));
        g2.fillRoundRect(x, y, width, 48, 8, 8);
        g2.setColor(infection >= 90 ? levelColor : new Color(111, 128, 92));
        g2.drawRoundRect(x, y, width - 1, 47, 8, 8);

        g2.setColor(Color.WHITE);
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        g2.drawString("Lây nhiễm", barX, y + 19);
        g2.setColor(levelColor);
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 16));
        String percentage = infection + "%";
        g2.drawString(percentage, barX + barWidth - g2.getFontMetrics().stringWidth(percentage), y + 19);

        g2.setColor(new Color(63, 67, 55));
        g2.fillRoundRect(barX, barY, barWidth, barHeight, 5, 5);
        int fill = Math.round(barWidth * infection / 100f);
        if (fill > 0) {
            g2.setColor(levelColor);
            g2.fillRoundRect(barX, barY, fill, barHeight, 5, 5);
        }
    }

    void renderEnemyNote(Graphics2D g2, EnemyNote note) {
        Graphics2D overlay = (Graphics2D) g2.create();
        try {
            overlay.setColor(new Color(0, 0, 0, 188));
            overlay.fillRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
            overlay.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            BufferedImage portrait = roomRenderer.getCachedImage(note.imagePath());
            int width = portrait == null ? 700 : 900;
            int height = 270;
            int x = (MainGame.WINDOW_WIDTH - width) / 2;
            int y = (MainGame.WINDOW_HEIGHT - height) / 2;
            Color accent = new Color(46, 211, 111);
            overlay.setPaint(new GradientPaint(x, y, new Color(9, 28, 19),
                    x, y + height, new Color(3, 10, 7)));
            overlay.fillRect(x, y, width, height);
            overlay.setColor(new Color(24, 87, 53));
            overlay.drawRect(x, y, width - 1, height - 1);
            overlay.drawLine(x + 28, y + 72, x + width - 28, y + 72);
            overlay.drawLine(x + 28, y + height - 56, x + width - 28, y + height - 56);
            overlay.setPaint(new GradientPaint(x, y, new Color(46, 211, 111, 80),
                    x, y + 9, new Color(46, 211, 111, 0)));
            overlay.fillRect(x + 1, y + 1, 71, 9);
            overlay.setColor(accent);
            overlay.fillRect(x, y, 72, 3);
            overlay.setFont(new Font(Font.MONOSPACED, Font.BOLD, 27));
            overlay.drawString(note.title(), x + 28, y + 49);

            if (portrait != null) {
                int portraitSize = 124;
                int portraitX = x + width - portraitSize - 28;
                int portraitY = y + 81;
                overlay.setPaint(new GradientPaint(portraitX, portraitY, new Color(13, 39, 25),
                        portraitX, portraitY + portraitSize, new Color(3, 9, 6)));
                overlay.fillRect(portraitX, portraitY, portraitSize, portraitSize);
                overlay.setColor(new Color(27, 104, 62));
                overlay.drawRect(portraitX, portraitY, portraitSize - 1, portraitSize - 1);
                double scale = Math.min((portraitSize - 16.0) / portrait.getWidth(),
                        (portraitSize - 16.0) / portrait.getHeight());
                int imageWidth = (int) Math.round(portrait.getWidth() * scale);
                int imageHeight = (int) Math.round(portrait.getHeight() * scale);
                overlay.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                overlay.drawImage(portrait,
                        portraitX + (portraitSize - imageWidth) / 2,
                        portraitY + (portraitSize - imageHeight) / 2,
                        imageWidth, imageHeight, null);
            }

            overlay.setColor(new Color(209, 228, 216));
            overlay.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 19));
            int lineY = y + 110;
            for (String line : note.body().split("\\R")) {
                overlay.drawString(line, x + 28, lineY);
                lineY += 28;
            }

            overlay.setColor(accent);
            overlay.setFont(new Font(Font.MONOSPACED, Font.BOLD, 15));
            overlay.drawString("[E] Đóng", x + 28, y + height - 24);
        } finally {
            overlay.dispose();
        }
    }

    private void renderPickupPrompt(Graphics2D g2, String text) {
        Graphics2D prompt = (Graphics2D) g2.create();
        try {
            prompt.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
            String key = "[E]";
            FontMetrics metrics = prompt.getFontMetrics();
            int infoOffset = 16 + metrics.stringWidth(key) + 14;
            int width = infoOffset + metrics.stringWidth(text) + 16;
            int height = metrics.getHeight() + 12;
            int x = (MainGame.WINDOW_WIDTH - width) / 2;
            int y = MainGame.WINDOW_HEIGHT - height - 24;
            int baseline = y + 6 + metrics.getAscent();

            prompt.setColor(new Color(0, 0, 0, 185));
            prompt.fillRect(x, y, width, height);
            prompt.setColor(new Color(95, 222, 129));
            prompt.fillRect(x, y, width, 1);
            prompt.drawString(key, x + 16, baseline);
            prompt.setColor(Color.WHITE);
            prompt.drawString(text, x + infoOffset, baseline);
        } finally {
            prompt.dispose();
        }
    }

    private void renderPlayerStats(Graphics2D g2, Player player) {
        Graphics2D hud = (Graphics2D) g2.create();
        try {
            hud.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

            hud.translate(10, 10);
            hud.scale(0.75, 0.75);
            int x = 0;
            int y = 0;
            hud.setFont(new Font("Minecraftia", Font.BOLD, 18));
            Firearm equippedFirearm = player.getCurrentWeapon() instanceof Firearm firearm ? firearm : null;
            String ammoText = equippedFirearm != null
                    ? equippedFirearm.getAmmo() + " / " + equippedFirearm.getReserveAmmo()
                    : null;
            int width = ammoText == null
                    ? 200
                    : Math.max(200, 140 + hud.getFontMetrics().stringWidth(ammoText) + 12);
            int height = 104;

            // Khung HUD ngoài.
            hud.setColor(new Color(35, 28, 22, 105));
            hud.fillRoundRect(x, y, width, height, 8, 8);
            hud.setColor(new Color(215, 196, 150, 100));
            hud.drawRoundRect(x, y, width - 1, height - 1, 8, 8);

            // Thanh HP.
            if (heartImage != null) {
                hud.drawImage(heartImage, x + 10, y + 10, 28, 28, null);
            }
            hud.setColor(Color.WHITE);
            hud.drawString(player.getHp() + " / " + player.getMaxHp(), x + 43, y + 29);

            int hpBarX = x + 128;
            int hpBarY = y + 13;
            int hpBarWidth = 58;
            int hpBarHeight = 16;
            double hpRatio = player.getMaxHp() <= 0
                    ? 0
                    : (double) player.getHp() / player.getMaxHp();

            hud.setColor(new Color(45, 32, 25));
            hud.fillRect(hpBarX, hpBarY, hpBarWidth, hpBarHeight);
            hud.setColor(new Color(170, 35, 25));
            hud.fillRect(hpBarX + 2, hpBarY + 2,
                    (int) ((hpBarWidth - 4) * hpRatio), hpBarHeight - 4);

            // Thanh Armor ở hàng dưới, bên trái.
            hud.setColor(Color.WHITE);
            if (armorImage != null) {
                hud.drawImage(armorImage, x + 10, y + 43, 28, 28, null);
            }
            hud.drawString(String.valueOf(player.getArmor()), x + 43, y + 64);

            // Số đạn ở hàng dưới, bên phải (băng đạn / dự trữ).
            if (equippedFirearm != null) {
                if (bulletImage != null) {
                    hud.drawImage(bulletImage, x + 100, y + 33, 50, 50, null);
                }
                boolean reloading = equippedFirearm.isReloading();
                hud.setColor(reloading ? new Color(255, 210, 110) : Color.WHITE);
                hud.drawString(ammoText, x + 140, y + 64);
                if (reloading) {
                    int reloadBarW = 46;
                    int reloadBarH = 4;
                    hud.setColor(new Color(45, 32, 25));
                    hud.fillRect(x + 140, y + 68, reloadBarW, reloadBarH);
                    hud.setColor(new Color(255, 210, 110));
                    hud.fillRect(x + 140, y + 68,
                            (int) Math.round(reloadBarW * equippedFirearm.getReloadProgress()), reloadBarH);
                }
            }

            // Dash cooldown indicator: empty while recharging, full when Q is ready.
            int dashBarX = x + 48;
            int dashBarY = y + 83;
            int dashBarWidth = 138;
            int dashBarHeight = 12;
            double dashProgress = player.getDashCooldownProgress();
            hud.setFont(new Font("Minecraftia", Font.BOLD, 12));
            hud.setColor(new Color(45, 32, 25));
            hud.fillRoundRect(dashBarX, dashBarY, dashBarWidth, dashBarHeight, 6, 6);
            hud.setColor(dashProgress >= 1.0
                    ? new Color(65, 190, 105)
                    : new Color(70, 145, 190));
            hud.fillRoundRect(dashBarX + 2, dashBarY + 2,
                    (int) ((dashBarWidth - 4) * dashProgress), dashBarHeight - 4, 5, 5);
        } finally {
            hud.dispose();
        }
    }

    private void renderMiniMap(Graphics2D g2, WorldMap worldMap) {
        int cellSize = 11;
        int gap = 2;
        int gridSize = WorldMap.GRID_SIZE;
        int mapWidth = gridSize * cellSize + (gridSize - 1) * gap;
        int mapHeight = gridSize * cellSize + (gridSize - 1) * gap;
        int startX = MainGame.WINDOW_WIDTH - mapWidth - 18;
        int startY = 18;
        Room terminalRoom = worldMap.getMechanic() instanceof ExperimentController experiment
                ? experiment.getExitRoom() : null;

        Graphics2D mini = (Graphics2D) g2.create();
        try {
            mini.setColor(new Color(20, 20, 25, 90));
            mini.fillRoundRect(startX - 5, startY - 5, mapWidth + 10, mapHeight + 10, 8, 8);

            for (int gx = 0; gx < gridSize; gx++) {
                for (int gy = 0; gy < gridSize; gy++) {
                    Room room = worldMap.getRoom(gx, gy);
                    if (room == null) {
                        continue;
                    }

                    if (!room.isVisited() && !worldMap.hasVisitedNeighbor(gx, gy)) {
                        continue;
                    }

                    int x = startX + gx * (cellSize + gap);
                    int y = startY + gy * (cellSize + gap);

                    if (room == worldMap.getCurrentRoom()) {
                        mini.setColor(new Color(78, 180, 220, 210));
                    } else if (room.isVisited()) {
                        mini.setColor(new Color(145, 145, 145, 125));
                    } else {
                        mini.setColor(new Color(45, 45, 55, 125));
                    }
                    mini.fillRoundRect(x, y, cellSize, cellSize, 2, 2);

                    if (room.getRoomType() == Room.RoomType.BOSS) {
                        mini.setColor(Color.RED);
                        mini.fillOval(x + 3, y + 3, cellSize - 6, cellSize - 6);
                    }

                    if (room.getRoomType() == Room.RoomType.SPAWN) {
                        mini.setColor(Color.YELLOW);
                        mini.fillOval(x + 3, y + 3, cellSize - 6, cellSize - 6);
                    }

                    if (room == terminalRoom) {
                        drawTerminalMapMarker(mini, x, y);
                    }
                }
            }
        } finally {
            mini.dispose();
        }
    }

    private static void drawTerminalMapMarker(Graphics2D mini, int x, int y) {
        Path2D check = new Path2D.Double();
        check.moveTo(x + 2, y + 5.5);
        check.lineTo(x + 4.5, y + 8);
        check.lineTo(x + 9, y + 3);
        mini.setStroke(new BasicStroke(3.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        mini.setColor(new Color(15, 30, 21));
        mini.draw(check);
        mini.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        mini.setColor(new Color(122, 255, 148));
        mini.draw(check);
    }

    private void renderExperimentHud(Graphics2D g2, ExperimentController experiment, Room room) {
        Graphics2D hud = (Graphics2D) g2.create();
        try {
            hud.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            String progress = "Đã cắm " + experiment.getKeysInserted() + "/" + experiment.getKeysRequired();
            String carry = "Đang mang " + (experiment.isCarryingKey() ? "1 chìa khóa" : "0 chìa khóa");
            int panelWidth = Math.max(hud.getFontMetrics().stringWidth(progress),
                    hud.getFontMetrics().stringWidth(carry)) + 16;
            hud.setColor(new Color(10, 24, 32, 205));
            hud.fillRoundRect(10, 94, panelWidth, 39, 8, 8);
            hud.setColor(new Color(165, 220, 235));
            hud.drawString(progress, 18, 109);
            hud.drawString(carry, 18, 125);
            String name = null;
            if (room == experiment.getSpecimenRoom()) {
                name = "Specimen Room · Phòng vật mẫu";
            } else if (room == experiment.getExitRoom()) {
                name = experiment.getTerminal().isUnlocked() ? "ACCESS GRANTED" : "Phòng thoát hiểm";
            }
            if (name != null) {
                int width = hud.getFontMetrics().stringWidth(name);
                int x = (MainGame.WINDOW_WIDTH - width) / 2;
                hud.setColor(new Color(10, 24, 32, 205));
                hud.fillRoundRect(x - 9, 14, width + 18, 25, 7, 7);
                hud.setColor(new Color(200, 235, 245));
                hud.drawString(name, x, 31);
            }
        } finally {
            hud.dispose();
        }
    }

    private void renderBossHealthBar(Graphics2D g2, Room room) {
        if (room == null || room.getRoomType() != Room.RoomType.BOSS) {
            return;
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
        if (boss2Member == null && activeBoss == null) return;
        int hp = boss2Member != null ? encounterHp : activeBoss.getHp();
        int maxHp = boss2Member != null ? encounterMaxHp : activeBoss.getMaxHp();

        Graphics2D hg = (Graphics2D) g2.create();
        try {
            hg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int barW = 460;
            int barH = 18;
            int bx = (MainGame.WINDOW_WIDTH - barW) / 2;
            int by = MainGame.WINDOW_HEIGHT - 44;

            hg.setColor(new Color(10, 10, 14, 195));
            hg.fillRoundRect(bx - 10, by - 24, barW + 20, barH + 32, 8, 8);

            hg.setFont(new Font("SansSerif", Font.BOLD, 13));
            hg.setColor(new Color(242, 236, 220));
            String title = boss2Member != null ? boss2Member.getHealthBarTitle() : activeBoss.getHealthBarTitle();
            hg.drawString(title, bx, by - 6);

            String hpText = hp + " / " + maxHp;
            FontMetrics fm = hg.getFontMetrics();
            hg.drawString(hpText, bx + barW - fm.stringWidth(hpText), by - 6);

            hg.setColor(new Color(45, 20, 22));
            hg.fillRoundRect(bx, by, barW, barH, 6, 6);

            double ratio = Math.max(0.0, Math.min(1.0, hp / (double) Math.max(1, maxHp)));
            int fillW = (int) Math.round(barW * ratio);
            boolean enraged = boss2Member != null ? boss2Member.isHealthBarEnraged() : activeBoss.isHealthBarEnraged();
            hg.setColor(enraged ? new Color(232, 111, 44) : new Color(201, 56, 46));
            hg.fillRoundRect(bx, by, fillW, barH, 6, 6);

            double splitRatio = boss2Member != null
                    ? boss2Member.getHealthBarMarkerRatio()
                    : activeBoss.getHealthBarMarkerRatio();
            if (splitRatio > 0.0 && splitRatio < 1.0) {
                int splitX = bx + (int) Math.round(barW * splitRatio);
                hg.setColor(new Color(255, 255, 255, 210));
                hg.setStroke(new BasicStroke(2f));
                hg.drawLine(splitX, by - 2, splitX, by + barH + 2);
            }

            hg.setColor(new Color(220, 205, 175, 190));
            hg.setStroke(new BasicStroke(1.6f));
            hg.drawRoundRect(bx, by, barW, barH, 6, 6);
        } finally {
            hg.dispose();
        }
    }

    void renderMutedBadge(Graphics2D g2) {
        String text = "MUTED (M)";
        g2.setFont(new Font("Monospaced", Font.BOLD, 12));
        FontMetrics fm = g2.getFontMetrics();
        int padX = 10;
        int boxW = fm.stringWidth(text) + padX * 2;
        int boxH = 22;
        int boxX = (MainGame.WINDOW_WIDTH - boxW) / 2;
        int boxY = 12;
        g2.setColor(new Color(20, 14, 10, 195));
        g2.fillRoundRect(boxX, boxY, boxW, boxH, 6, 6);
        g2.setColor(new Color(196, 52, 46, 220));
        g2.drawRoundRect(boxX, boxY, boxW, boxH, 6, 6);
        g2.setColor(new Color(255, 228, 170));
        g2.drawString(text, boxX + padX, boxY + (boxH - fm.getHeight()) / 2 + fm.getAscent());
    }
}
