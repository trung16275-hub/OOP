package screens.render;

import game.GameClock;
import game.MainGame;
import map.Direction;
import map.FloorTheme;
import map.Room;
import map.WorldMap;
import model.Enemy;
import model.boss.BossEncounterMember;
import model.floor.FloorMechanic;
import model.note.EnemyNote;
import model.pickup.Pickup;
import model.player.Player;
import model.weapon.AlmondWater;
import model.weapon.Weapon;
import screens.AssetLoader;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/**
 * Renders all screen-space HUD and modal UI elements: interaction prompts, minimap,
 * player stats, floor/experiment progress, max-infection border, boss health bar, and enemy notes.
 */
public final class HudRenderer {
    private final EnvironmentSpriteCache sprites;
    private final BufferedImage heartImage;
    private final BufferedImage bulletImage;
    private final BufferedImage armorImage;

    public HudRenderer(EnvironmentSpriteCache sprites) {
        this.sprites = sprites;
        this.armorImage = AssetLoader.loadImage("/player/informationBar/armor.png");
        this.heartImage = AssetLoader.loadImage("/player/informationBar/heart.png");
        this.bulletImage = AssetLoader.loadImage("/player/informationBar/bullet.png");
    }

    public void renderHud(Graphics2D g2, Player player, Room room, WorldMap worldMap,
                          FloorMechanic mechanic, boolean muted) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (player != null && !player.isDead()) {
            renderInteractionPrompt(g2, player, room, worldMap, mechanic);
        }
        if (worldMap != null) {
            renderMiniMap(g2, worldMap);
        }
        if (player != null) {
            if (!player.isDead()) {
                if (mechanic != null && mechanic.showsInfectionHud() && player.getInfection() >= 100) {
                    renderInfectionWarningBorder(g2);
                }
                if (player.getHp() > 0 && player.getHp() <= 25) {
                    renderLowHpWarningBorder(g2);
                }
                if (player.isHurt()) {
                    renderHurtFlash(g2, player);
                }
            }
            renderPlayerStats(g2, player);
            renderWeaponHotbar(g2, player);
            FloorMechanic.ProgressHudView customHud = mechanic != null ? mechanic.getProgressHudView(room) : null;
            if (customHud != null) {
                renderCustomProgressHud(g2, customHud);
            } else if (worldMap != null) {
                renderFloorProgress(g2, player, worldMap);
            }
            if (!player.isDead() && player.getMovementEffects().hasActiveBuff()) {
                renderStimulantBuffBadge(g2);
            }
        }
        renderBossHealthBar(g2, room);
        if (muted && (mechanic == null || !mechanic.isHandlingDeath())) {
            renderMutedBadge(g2);
        }
    }

    public void renderFloorBanner(Graphics2D g2, FloorTheme theme, int floorLevel, double remainingSeconds) {
        if (theme == null || remainingSeconds <= 0.0) {
            return;
        }
        double total = 2.8;
        double elapsed = Math.max(0.0, total - remainingSeconds);
        float alpha = (float) Math.min(1.0, Math.min(elapsed / 0.28, remainingSeconds / 0.75));
        if (alpha <= 0.02f) {
            return;
        }

        String title = theme.getFloorName();
        String subtitle = switch (floorLevel) {
            case 2 -> "Thu thập " + theme.getKeysRequired() + " chìa khóa · Né hơi nóng áp suất cao";
            case 3 -> "Tìm thẻ khóa · Kích hoạt thiết bị thoát hiểm";
            default -> "Thu thập " + theme.getKeysRequired() + " chìa khóa · Mở khóa cửa Boss";
        };

        Graphics2D banner = (Graphics2D) g2.create();
        try {
            banner.setComposite(AlphaComposite.SrcOver.derive(alpha));
            banner.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            Font titleFont = new Font(Font.SANS_SERIF, Font.BOLD, 18);
            Font subFont = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
            banner.setFont(titleFont);
            FontMetrics titleFm = banner.getFontMetrics();
            banner.setFont(subFont);
            FontMetrics subFm = banner.getFontMetrics();

            int boxW = Math.max(titleFm.stringWidth(title), subFm.stringWidth(subtitle)) + 44;
            int boxH = 54;
            int bx = (MainGame.WINDOW_WIDTH - boxW) / 2;
            int by = 46;

            banner.setColor(new Color(14, 12, 9, 210));
            banner.fillRoundRect(bx, by, boxW, boxH, 10, 10);
            banner.setColor(new Color(215, 186, 125, 200));
            banner.setStroke(new BasicStroke(1.5f));
            banner.drawRoundRect(bx, by, boxW, boxH, 10, 10);

            banner.setFont(titleFont);
            banner.setColor(new Color(255, 232, 165));
            int tx = bx + (boxW - titleFm.stringWidth(title)) / 2;
            banner.drawString(title, tx, by + 24);

            banner.setFont(subFont);
            banner.setColor(new Color(220, 216, 202));
            int sx = bx + (boxW - subFm.stringWidth(subtitle)) / 2;
            banner.drawString(subtitle, sx, by + 43);
        } finally {
            banner.dispose();
        }
    }

    private void renderMutedBadge(Graphics2D g2) {
        String text = "TẮT TIẾNG (M)";
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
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

    public void renderEnemyNote(Graphics2D g2, EnemyNote note) {
        Graphics2D overlay = (Graphics2D) g2.create();
        try {
            overlay.setColor(new Color(0, 0, 0, 188));
            overlay.fillRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
            overlay.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            BufferedImage portrait = sprites.getImage(note.imagePath());
            int width = portrait == null ? 700 : 900;
            Font bodyFont = new Font(Font.SANS_SERIF, Font.PLAIN, 18);
            overlay.setFont(bodyFont);
            FontMetrics bodyFm = overlay.getFontMetrics();
            int maxBodyWidth = portrait == null ? (width - 56) : (width - 56 - 124 - 24);
            java.util.List<String> wrappedLines = wrapNoteLines(note.body(), bodyFm, maxBodyWidth);
            int lineHeight = 26;
            int contentHeight = Math.max(portrait != null ? 132 : 84, wrappedLines.size() * lineHeight + 12);
            int height = Math.max(270, 110 + contentHeight + 58);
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
            overlay.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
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
            overlay.setFont(bodyFont);
            int lineY = y + 106;
            for (String line : wrappedLines) {
                overlay.drawString(line, x + 28, lineY);
                lineY += lineHeight;
            }

            overlay.setColor(accent);
            overlay.setFont(new Font(Font.MONOSPACED, Font.BOLD, 15));
            overlay.drawString("[E] Đóng", x + 28, y + height - 24);
        } finally {
            overlay.dispose();
        }
    }

    private static java.util.List<String> wrapNoteLines(String body, FontMetrics fm, int maxWidth) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (body == null || body.isEmpty()) {
            return out;
        }
        for (String paragraph : body.split("\\R")) {
            if (paragraph.isBlank()) {
                out.add("");
                continue;
            }
            String[] words = paragraph.split("\\s+");
            StringBuilder current = new StringBuilder();
            for (String word : words) {
                String candidate = current.isEmpty() ? word : current + " " + word;
                if (!current.isEmpty() && fm.stringWidth(candidate) > maxWidth) {
                    out.add(current.toString());
                    current.setLength(0);
                    current.append(word);
                } else {
                    current.setLength(0);
                    current.append(candidate);
                }
            }
            if (!current.isEmpty()) {
                out.add(current.toString());
            }
        }
        return out;
    }

    private static void renderInteractionPrompt(Graphics2D g2, Player player, Room room,
                                                WorldMap worldMap, FloorMechanic mechanic) {
        boolean avoidBossBar = room != null && room.getRoomType() == Room.RoomType.BOSS;
        Rectangle playerBounds = player.getMovementBounds();
        String noteId = room.findNearbyEnemyNote(playerBounds);
        boolean nearBossDoor = worldMap != null && worldMap.isNearLockedBossDoor(playerBounds);
        String mechanicPrompt = mechanic.getInteractionPrompt(worldMap, room, playerBounds);
        if (mechanicPrompt != null) {
            renderPickupPrompt(g2, mechanicPrompt, avoidBossBar);
        } else if (nearBossDoor && !mechanic.handlesKeyProgression()
                && worldMap.getKeysCollected() >= worldMap.getKeysRequired()) {
            renderPickupPrompt(g2, "Mở cửa phòng boss", avoidBossBar);
        } else if (EnemyNote.exists(noteId)) {
            renderPickupPrompt(g2, "Đọc hồ sơ", avoidBossBar);
        } else {
            Pickup pickup = room.findNearestPickup(playerBounds);
            String pickupPrompt = mechanic.getPickupPrompt(pickup);
            if (pickupPrompt != null) {
                renderPickupPrompt(g2, pickupPrompt, avoidBossBar);
            } else if (nearBossDoor && !mechanic.handlesKeyProgression()) {
                renderPickupPrompt(g2, "Cần đủ " + worldMap.getKeysRequired() + " chìa khóa", avoidBossBar);
            }
        }
    }

    private static void renderPickupPrompt(Graphics2D g2, String text, boolean avoidBossBar) {
        Graphics2D prompt = (Graphics2D) g2.create();
        try {
            prompt.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            prompt.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            String key = "[E]";
            FontMetrics metrics = prompt.getFontMetrics();
            int infoOffset = 16 + metrics.stringWidth(key) + 12;
            int width = infoOffset + metrics.stringWidth(text) + 16;
            int height = metrics.getHeight() + 12;
            int x = (MainGame.WINDOW_WIDTH - width) / 2;
            int y = MainGame.WINDOW_HEIGHT - height - (avoidBossBar ? 78 : 24);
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

    private static void renderInfectionWarningBorder(Graphics2D g2) {
        double pulse = 0.5 + 0.5 * Math.sin(GameClock.millis() / 220.0);
        int alpha = (int) Math.round(32 + 36 * pulse);
        renderScreenEdgeBorder(g2, new Color(145, 35, 30, alpha), 18);
    }

    private static void renderLowHpWarningBorder(Graphics2D g2) {
        double pulse = 0.5 + 0.5 * Math.sin(GameClock.millis() / 190.0);
        int alpha = (int) Math.round(22 + 30 * pulse);
        renderScreenEdgeBorder(g2, new Color(190, 26, 26, alpha), 12);
    }

    private static void renderHurtFlash(Graphics2D g2, Player player) {
        long elapsedMs = Math.max(0L, GameClock.millis() - player.getHurtAnimationStartTime());
        double fade = Math.max(0.0, 1.0 - elapsedMs / 300.0);
        int alpha = (int) Math.round(92 * fade);
        if (alpha > 0) {
            renderScreenEdgeBorder(g2, new Color(215, 32, 28, alpha), 24);
        }
    }

    private static void renderScreenEdgeBorder(Graphics2D g2, Color color, int thickness) {
        Graphics2D border = (Graphics2D) g2.create();
        try {
            border.setColor(color);
            border.fillRect(0, 0, MainGame.WINDOW_WIDTH, thickness);
            border.fillRect(0, MainGame.WINDOW_HEIGHT - thickness, MainGame.WINDOW_WIDTH, thickness);
            border.fillRect(0, thickness, thickness, MainGame.WINDOW_HEIGHT - thickness * 2);
            border.fillRect(MainGame.WINDOW_WIDTH - thickness, thickness,
                    thickness, MainGame.WINDOW_HEIGHT - thickness * 2);
        } finally {
            border.dispose();
        }
    }

    private static void renderStimulantBuffBadge(Graphics2D g2) {
        String label = "CƯỜNG HÓA · +35% TỐC ĐỘ";
        Graphics2D pill = (Graphics2D) g2.create();
        try {
            pill.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            pill.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
            int boxW = pill.getFontMetrics().stringWidth(label) + 18;
            int boxH = 22;
            double pulse = 0.5 + 0.5 * Math.sin(GameClock.millis() / 160.0);
            pill.setColor(new Color(48, 18, 22, 210));
            pill.fillRoundRect(10, 140, boxW, boxH, 7, 7);
            pill.setColor(new Color(245, 196, 82, (int) Math.round(165 + 75 * pulse)));
            pill.drawRoundRect(10, 140, boxW, boxH, 7, 7);
            pill.setColor(new Color(255, 228, 145));
            pill.drawString(label, 19, 155);
        } finally {
            pill.dispose();
        }
    }

    private static void renderFloorProgress(Graphics2D g2, Player player, WorldMap worldMap) {
        boolean showInfection = worldMap.getMechanic() != null && worldMap.getMechanic().showsInfectionHud();
        boolean maxInfection = showInfection && player.getInfection() >= 100;
        g2.setColor(new Color(20, 26, 18, 200));
        g2.fillRoundRect(10, 94, maxInfection ? 168 : 158, showInfection ? 40 : 24, 8, 8);
        g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        if (showInfection) {
            g2.setColor(maxInfection ? new Color(255, 95, 85) : new Color(190, 230, 147));
            g2.drawString("Nhiễm độc " + player.getInfection() + "%" + (maxInfection ? " !" : ""), 20, 110);
        }
        g2.setColor(Color.WHITE);
        g2.drawString("Chìa khóa " + worldMap.getKeysCollected() + "/" + worldMap.getKeysRequired(),
                20, showInfection ? 126 : 110);
    }

    private static void renderCustomProgressHud(Graphics2D g2, FloorMechanic.ProgressHudView view) {
        Graphics2D hud = (Graphics2D) g2.create();
        try {
            hud.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            String progress = view.primaryLine();
            String carry = view.secondaryLine();
            int panelWidth = Math.max(hud.getFontMetrics().stringWidth(progress),
                    hud.getFontMetrics().stringWidth(carry)) + 16;
            hud.setColor(new Color(10, 24, 32, 205));
            hud.fillRoundRect(10, 94, panelWidth, 39, 8, 8);
            hud.setColor(new Color(165, 220, 235));
            hud.drawString(progress, 18, 109);
            hud.drawString(carry, 18, 125);
            String name = view.roomBanner();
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

    private void renderPlayerStats(Graphics2D g2, Player player) {
        Graphics2D hud = (Graphics2D) g2.create();
        try {
            hud.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            hud.translate(10, 10);
            hud.scale(0.75, 0.75);

            int x = 0;
            int y = 0;
            hud.setFont(new Font("Minecraftia", Font.BOLD, 18));
            Weapon equipped = player.getCurrentWeapon();
            String ammoText = equipped != null ? equipped.getAmmoHudText() : null;
            int width = ammoText == null
                    ? 200
                    : Math.max(200, 140 + hud.getFontMetrics().stringWidth(ammoText) + 12);
            int height = 104;

            hud.setColor(new Color(35, 28, 22, 105));
            hud.fillRoundRect(x, y, width, height, 8, 8);
            hud.setColor(new Color(215, 196, 150, 100));
            hud.drawRoundRect(x, y, width - 1, height - 1, 8, 8);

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

            hud.setColor(Color.WHITE);
            if (armorImage != null) {
                hud.drawImage(armorImage, x + 10, y + 43, 28, 28, null);
            }
            hud.drawString(String.valueOf(player.getArmor()), x + 43, y + 64);

            if (ammoText != null) {
                if (bulletImage != null) {
                    hud.drawImage(bulletImage, x + 100, y + 33, 50, 50, null);
                }
                boolean reloading = equipped.isReloading();
                hud.setColor(reloading ? new Color(255, 210, 110) : Color.WHITE);
                hud.drawString(ammoText, x + 140, y + 64);
                if (reloading) {
                    int reloadBarW = 46;
                    int reloadBarH = 4;
                    hud.setColor(new Color(45, 32, 25));
                    hud.fillRect(x + 140, y + 68, reloadBarW, reloadBarH);
                    hud.setColor(new Color(255, 210, 110));
                    hud.fillRect(x + 140, y + 68,
                            (int) Math.round(reloadBarW * equipped.getReloadProgress()), reloadBarH);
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

    private static void renderWeaponHotbar(Graphics2D g2, Player player) {
        int slotW = 46;
        int slotH = 34;
        int gap = 4;
        int startX = 12;
        int startY = MainGame.WINDOW_HEIGHT - slotH - 12;

        String[] labels = {"Gậy", "Lục", "Shot", "AK47", "Nước"};
        Weapon current = player.getCurrentWeapon();

        Graphics2D bar = (Graphics2D) g2.create();
        try {
            bar.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            for (int i = 0; i < labels.length; i++) {
                int slotNum = i + 1;
                Weapon owned = player.getWeaponForSlot(slotNum);
                boolean active = owned != null && owned == current;
                int x = startX + i * (slotW + gap);

                bar.setColor(active ? new Color(46, 72, 42, 220)
                        : (owned != null ? new Color(24, 22, 20, 195) : new Color(18, 16, 16, 125)));
                bar.fillRoundRect(x, startY, slotW, slotH, 6, 6);

                bar.setColor(active ? new Color(125, 232, 130)
                        : (owned != null ? new Color(165, 152, 122, 145) : new Color(80, 75, 70, 90)));
                bar.setStroke(new BasicStroke(active ? 1.8f : 1.0f));
                bar.drawRoundRect(x, startY, slotW, slotH, 6, 6);

                bar.setFont(new Font(Font.MONOSPACED, Font.BOLD, 10));
                bar.setColor(active ? new Color(160, 255, 160)
                        : (owned != null ? new Color(215, 196, 150) : new Color(115, 110, 105)));
                bar.drawString(String.valueOf(slotNum), x + 4, startY + 11);

                bar.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 10));
                bar.setColor(owned != null ? Color.WHITE : new Color(115, 110, 105));
                bar.drawString(labels[i], x + 15, startY + 11);

                if (owned != null) {
                    String badge = owned instanceof AlmondWater bottle
                            ? bottle.getUsesLeft() + "/" + AlmondWater.MAX_USES
                            : (owned.getAmmoHudText() != null ? owned.getAmmoHudText() : "∞");
                    bar.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 9));
                    bar.setColor(active ? new Color(220, 250, 200) : new Color(195, 195, 185));
                    bar.drawString(badge, x + 5, startY + 27);
                }
            }
        } finally {
            bar.dispose();
        }
    }

    private static void renderMiniMap(Graphics2D g2, WorldMap worldMap) {
        int cellSize = 11;
        int gap = 2;
        int gridSize = WorldMap.GRID_SIZE;
        int mapWidth = gridSize * cellSize + (gridSize - 1) * gap;
        int mapHeight = gridSize * cellSize + (gridSize - 1) * gap;
        int startX = MainGame.WINDOW_WIDTH - mapWidth - 18;
        int startY = 18;

        Graphics2D mini = (Graphics2D) g2.create();
        try {
            mini.setColor(new Color(20, 20, 25, 105));
            mini.fillRoundRect(startX - 5, startY - 5, mapWidth + 10, mapHeight + 10, 8, 8);

            // Draw door corridors first between revealed rooms
            mini.setColor(new Color(145, 145, 155, 160));
            for (int gx = 0; gx < gridSize; gx++) {
                for (int gy = 0; gy < gridSize; gy++) {
                    Room room = worldMap.getRoom(gx, gy);
                    if (room == null) continue;
                    boolean visible = room.isVisited() || worldMap.hasVisitedNeighbor(gx, gy);
                    if (!visible) continue;
                    int x = startX + gx * (cellSize + gap);
                    int y = startY + gy * (cellSize + gap);

                    if (room.hasDoor(Direction.EAST) && gx + 1 < gridSize) {
                        Room east = worldMap.getRoom(gx + 1, gy);
                        if (east != null && (east.isVisited() || room.isVisited())) {
                            mini.fillRect(x + cellSize, y + cellSize / 2 - 1, gap, 3);
                        }
                    }
                    if (room.hasDoor(Direction.SOUTH) && gy + 1 < gridSize) {
                        Room south = worldMap.getRoom(gx, gy + 1);
                        if (south != null && (south.isVisited() || room.isVisited())) {
                            mini.fillRect(x + cellSize / 2 - 1, y + cellSize, 3, gap);
                        }
                    }
                }
            }

            for (int gx = 0; gx < gridSize; gx++) {
                for (int gy = 0; gy < gridSize; gy++) {
                    Room room = worldMap.getRoom(gx, gy);
                    if (room == null) continue;
                    if (!room.isVisited() && !worldMap.hasVisitedNeighbor(gx, gy)) continue;

                    int x = startX + gx * (cellSize + gap);
                    int y = startY + gy * (cellSize + gap);

                    if (room == worldMap.getCurrentRoom()) {
                        mini.setColor(new Color(78, 180, 220, 220));
                    } else if (room.isVisited()) {
                        mini.setColor(new Color(145, 145, 145, 135));
                    } else {
                        mini.setColor(new Color(52, 52, 64, 145));
                    }
                    mini.fillRoundRect(x, y, cellSize, cellSize, 2, 2);

                    if (room.getRoomType() == Room.RoomType.BOSS) {
                        mini.setColor(Color.RED);
                        mini.fillOval(x + 3, y + 3, cellSize - 6, cellSize - 6);
                    } else if (room.getRoomType() == Room.RoomType.SPAWN) {
                        mini.setColor(Color.YELLOW);
                        mini.fillOval(x + 3, y + 3, cellSize - 6, cellSize - 6);
                    } else if (room.getRoomType() == Room.RoomType.EXIT) {
                        mini.setColor(new Color(85, 230, 145));
                        mini.fillOval(x + 3, y + 3, cellSize - 6, cellSize - 6);
                    }
                }
            }
        } finally {
            mini.dispose();
        }
    }

    private static void renderBossHealthBar(Graphics2D g2, Room room) {
        if (room == null || room.getRoomType() != Room.RoomType.BOSS) {
            return;
        }
        BossEncounterMember primary = null;
        int totalHp = 0;
        int totalMaxHp = 0;
        boolean enraged = false;
        double markerRatio = -1.0;

        for (Enemy e : room.getEnemies()) {
            if (e instanceof BossEncounterMember member && !member.isDead()) {
                if (primary == null) {
                    primary = member;
                }
                totalHp += Math.max(0, member.getHp());
                totalMaxHp += Math.max(0, member.getMaxHp());
                enraged |= member.isHealthBarEnraged();
                double marker = member.getHealthBarMarkerRatio();
                if (marker > 0.0 && marker < 1.0) {
                    markerRatio = marker;
                }
            }
        }
        if (primary == null || totalMaxHp <= 0) {
            return;
        }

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
            hg.drawString(primary.getHealthBarTitle(), bx, by - 6);

            String hpText = totalHp + " / " + totalMaxHp;
            FontMetrics fm = hg.getFontMetrics();
            hg.drawString(hpText, bx + barW - fm.stringWidth(hpText), by - 6);

            hg.setColor(new Color(45, 20, 22));
            hg.fillRoundRect(bx, by, barW, barH, 6, 6);

            double ratio = Math.max(0.0, Math.min(1.0, totalHp / (double) totalMaxHp));
            int fillW = (int) Math.round(barW * ratio);
            hg.setColor(enraged ? new Color(232, 111, 44) : new Color(201, 56, 46));
            hg.fillRoundRect(bx, by, fillW, barH, 6, 6);

            if (markerRatio > 0.0 && markerRatio < 1.0) {
                int splitX = bx + (int) Math.round(barW * markerRatio);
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
}
