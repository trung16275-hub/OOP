package screens.render;

import game.GameClock;
import map.Room;
import model.Combatant;
import model.Enemy;
import model.Projectile;
import model.RoomEffect;
import model.boss.Boss4;
import model.boss.boss2.AcidTrail;
import model.pickup.ContainerPickup;
import model.pickup.Pickup;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.AlmondWater;
import model.weapon.Weapon;
import screens.AnimationCatalog;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Stroke;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Renders world-space pickups, Y-sorted room props, player and enemy sprites,
 * Boss4 special visuals, projectiles, and room effects.
 */
public final class EntityRenderer {
    // Frame durations (ms) for player animation states; increase to slow playback.
    private static final int PLAYER_IDLE_FRAME_DURATION_MS = 250;
    private static final int PLAYER_WALK_FRAME_DURATION_MS = 190;
    private static final int PLAYER_ATTACK_FRAME_DURATION_MS = 80;
    private static final int PLAYER_PICKUP_FRAME_DURATION_MS = 140;
    private static final int PLAYER_INTERACT_FRAME_DURATION_MS = 140;
    private static final int PLAYER_DEATH_FRAME_DURATION_MS = 200;

    // Horizontal body offsets from each Bat frame's center, as fractions of frame height.
    private static final float[] BAT_IDLE_BODY_OFFSETS = {0.08f, 0.08f, 0.08f, 0.06f};
    private static final float[] BAT_WALK_BODY_OFFSETS = {-0.10f, -0.13f, -0.03f, -0.10f};
    private static final float[] BAT_ATTACK_BODY_OFFSETS = {0.12f, -0.04f, -0.21f, -0.10f};
    private static final float[] BAT_HURT_BODY_OFFSETS = {0.02f, 0.17f, 0.02f, -0.09f};

    private final EnvironmentSpriteCache sprites;
    private final AnimationCatalog animations;
    private final Map<String, Integer> referenceFrameHeights = new HashMap<>();

    public EntityRenderer(EnvironmentSpriteCache sprites, AnimationCatalog animations) {
        this.sprites = sprites;
        this.animations = animations;
    }

    public int getPlayerDeathDurationMs(Player player) {
        BufferedImage[] frames = animations.getFrames(getPlayerSpriteKey(player) + ".death");
        return frames == null ? 0 : frames.length * PLAYER_DEATH_FRAME_DURATION_MS;
    }

    public void renderGroundPickups(Graphics2D g2, Room room) {
        double pulse = 0.5 + 0.5 * Math.sin(GameClock.millis() / 260.0);
        Color oldColor = g2.getColor();
        for (Pickup pickup : room.getPickups()) {
            if (!(pickup instanceof ContainerPickup)) {
                RoomProp prop = pickup.prop();
                int glowAlpha = (int) Math.round(35 + 35 * pulse);
                g2.setColor(new Color(255, 224, 130, glowAlpha));
                g2.fillOval(prop.x() - 3, prop.y() + prop.height() - 10, prop.width() + 6, 12);
                BufferedImage sprite = sprites.getImage(prop.spriteKey());
                if (sprite != null) {
                    g2.drawImage(sprite, prop.x(), prop.y(), prop.width(), prop.height(), null);
                }
            }
        }
        g2.setColor(oldColor);
    }

    public void renderRoomEffects(Graphics2D g2, List<RoomEffect> roomEffects) {
        if (roomEffects == null) return;
        for (RoomEffect effect : roomEffects) {
            if (effect == null || effect.isExpired()) continue;
            if (effect instanceof AcidTrail acidTrail) {
                renderAcidTrail(g2, acidTrail.getBounds());
            }
        }
    }

    private static void renderAcidTrail(Graphics2D g2, Rectangle bounds) {
        Graphics2D graphics = (Graphics2D) g2.create();
        try {
            graphics.setColor(new Color(50, 255, 30, 35));
            graphics.fillOval(bounds.x - 5, bounds.y - 5, bounds.width + 10, bounds.height + 10);
            graphics.setColor(new Color(80, 220, 30, 150));
            graphics.fillOval(bounds.x, bounds.y, bounds.width, bounds.height);
            graphics.setColor(new Color(170, 255, 60, 180));
            graphics.fillOval(bounds.x + 8, bounds.y + 8, bounds.width - 16, bounds.height - 16);
        } finally {
            graphics.dispose();
        }
    }

    public void renderEntitiesAndPropsYSorted(Graphics2D g2, Room room, Player player, long playerDeathElapsedMs) {
        record RenderEntry(int sortY, Runnable draw) {}
        List<RenderEntry> entries = new ArrayList<>();

        for (RoomProp prop : room.getProps()) {
            BufferedImage sprite = sprites.getImage(prop.spriteKey());
            entries.add(new RenderEntry(prop.y() + prop.height(), () -> {
                int shadowW = Math.round(prop.width() * 0.9f);
                int shadowH = Math.max(8, Math.round(shadowW * 0.30f));
                sprites.drawContactShadow(g2, prop.x() + prop.width() / 2, prop.y() + prop.height() - 2, shadowW, shadowH);
                if (sprite != null) {
                    g2.drawImage(sprite, prop.x(), prop.y(), prop.width(), prop.height(), null);
                } else {
                    g2.setColor(new Color(95, 80, 65));
                    g2.fillRect(prop.x(), prop.y(), prop.width(), prop.height());
                }
            }));
        }

        for (Enemy enemy : room.getEnemies()) {
            if (enemy == null || enemy.isRemovable()) {
                continue;
            }
            int sortY = (int) Math.round(enemy.getY() + enemy.getHeight());
            entries.add(new RenderEntry(sortY, () -> {
                if (enemy instanceof Boss4 boss4) {
                    renderBoss4SafeZone(g2, boss4);
                    if (boss4.isSubmergedInWall()) {
                        renderBoss4WallShadow(g2, boss4);
                    } else {
                        if (boss4.isExposed()) {
                            renderBoss4ExposedAura(g2, boss4);
                        }
                        renderEnemy(g2, boss4);
                    }
                    if (!boss4.isStunned()) renderBoss4Arm(g2, boss4);
                } else {
                    renderEnemy(g2, enemy);
                }
            }));
        }

        if (player != null) {
            int sortY = (int) Math.round(player.getY() + player.getHeight());
            Rectangle playerBounds = player.getMovementBounds();
            boolean obscuredBySteam = room.getSteamHazards().stream().anyMatch(pipe -> pipe.isActiveAt(playerBounds));
            entries.add(new RenderEntry(sortY, () -> {
                if (!obscuredBySteam) {
                    renderPlayer(g2, player, playerDeathElapsedMs);
                    return;
                }

                Graphics2D obscured = (Graphics2D) g2.create();
                try {
                    obscured.setComposite(AlphaComposite.SrcOver.derive(0.45f));
                    renderPlayer(obscured, player, playerDeathElapsedMs);
                } finally {
                    obscured.dispose();
                }
            }));
        }

        entries.sort(Comparator.comparingInt(RenderEntry::sortY));
        for (RenderEntry entry : entries) {
            entry.draw().run();
        }
    }

    public void renderProjectiles(Graphics2D g2, List<Projectile> projectiles) {
        if (projectiles == null) return;
        for (Projectile projectile : projectiles) {
            if (projectile == null || !projectile.isActive()) continue;
            Rectangle b = projectile.getBounds();
            sprites.drawContactShadow(g2, b.x + b.width / 2, b.y + b.height + 16, b.width + 4, Math.max(4, b.height / 2));
            if (projectile.getKind() == Projectile.Kind.ALMOND_WATER) {
                BufferedImage bottle = sprites.getImage(AlmondWater.SPRITE_PATH);
                if (bottle != null) {
                    g2.drawImage(bottle, b.x, b.y, b.width, b.height, null);
                    continue;
                }
            }
            g2.setColor(new Color(255, 200, 70, 95));
            g2.fillOval(b.x - 3, b.y - 3, b.width + 6, b.height + 6);
            g2.setColor(new Color(255, 240, 150));
            g2.fillOval(b.x, b.y, b.width, b.height);
        }
    }

    public void renderEnemyProjectiles(Graphics2D g2, List<Projectile> enemyProjectiles) {
        if (enemyProjectiles == null) return;
        for (Projectile projectile : enemyProjectiles) {
            if (projectile == null || !projectile.isActive()) continue;
            Rectangle b = projectile.getBounds();
            if (projectile.getKind() == Projectile.Kind.BULLET) {
                g2.setColor(new Color(255, 65, 40, 110));
                g2.fillOval(b.x - 4, b.y - 4, b.width + 8, b.height + 8);
                g2.setColor(new Color(255, 115, 50));
                g2.fillOval(b.x, b.y, b.width, b.height);
                g2.setColor(new Color(255, 220, 150));
                g2.fillOval(b.x + 2, b.y + 2, Math.max(2, b.width - 4), Math.max(2, b.height - 4));
                continue;
            }
            Graphics2D ag = (Graphics2D) g2.create();
            try {
                ag.setColor(new Color(50, 255, 50, 70));
                ag.fillOval(b.x - 5, b.y - 5, b.width + 10, b.height + 10);
                ag.setColor(new Color(80, 220, 30));
                ag.fillOval(b.x, b.y, b.width, b.height);
                ag.setColor(new Color(190, 255, 80));
                ag.fillOval(b.x + 3, b.y + 3, Math.max(2, b.width - 6), Math.max(2, b.height - 6));
            } finally {
                ag.dispose();
            }
        }
    }

    private static String getPlayerSpriteKey(Player player) {
        Weapon weapon = player.getCurrentWeapon();
        return weapon != null ? weapon.getPlayerSpriteKey() : "player_unarmed";
    }

    private void renderPlayer(Graphics2D g2, Player player, long deathElapsedMs) {
        int x = (int) player.getX();
        int y = (int) player.getY();
        int w = player.getWidth();
        int h = player.getHeight();
        Weapon weapon = player.getCurrentWeapon();
        String spriteKey = getPlayerSpriteKey(player);
        String holdAnimKey = weapon != null ? weapon.getHoldAnimationKey() : null;
        long now = GameClock.millis();

        BufferedImage[] pickupFrames = animations.getFrames("player.pickup");
        long pickupStartTime = player.getPickupAnimationStartTime();
        long pickupEndTime = pickupStartTime
                + (pickupFrames == null ? 0 : pickupFrames.length * PLAYER_PICKUP_FRAME_DURATION_MS);
        BufferedImage[] interactFrames = animations.getFrames("player.interact");
        long interactStartTime = player.getInteractAnimationStartTime();
        if (interactStartTime >= pickupStartTime && interactStartTime < pickupEndTime) {
            interactStartTime = pickupEndTime;
        }
        long interactEndTime = interactStartTime
                + (interactFrames == null ? 0 : interactFrames.length * PLAYER_INTERACT_FRAME_DURATION_MS);

        String state = player.isDead() ? "death"
                : pickupStartTime > 0 && now < pickupEndTime ? "pickup"
                : interactStartTime > 0 && now >= interactStartTime && now < interactEndTime ? "interact"
                : player.isHurt() ? "hurt"
                : player.isDashing() ? "dash"
                : player.isAttacking() ? "attack"
                : player.isMoving() ? "walk" : "idle";
        BufferedImage[] frames = switch (state) {
            case "pickup" -> pickupFrames;
            case "interact" -> interactFrames;
            case "dash" -> animations.getFrames("player.dash");
            case "idle", "walk" -> animations.getFrames(holdAnimKey != null ? holdAnimKey : spriteKey + "." + state);
            default -> animations.getFrames(spriteKey + "." + state);
        };
        int frameDuration = switch (state) {
            case "attack" -> PLAYER_ATTACK_FRAME_DURATION_MS;
            case "walk" -> PLAYER_WALK_FRAME_DURATION_MS;
            default -> PLAYER_IDLE_FRAME_DURATION_MS;
        };

        if (frames != null && frames.length > 0) {
            int lastFrame = frames.length - 1;
            long hurtElapsed = Math.max(0L, now - player.getHurtAnimationStartTime());
            int frameIndex = switch (state) {
                case "death" -> (int) Math.min(deathElapsedMs / PLAYER_DEATH_FRAME_DURATION_MS, lastFrame);
                case "pickup" -> Math.min((int) ((now - pickupStartTime) / PLAYER_PICKUP_FRAME_DURATION_MS), lastFrame);
                case "interact" -> Math.min((int) ((now - interactStartTime) / PLAYER_INTERACT_FRAME_DURATION_MS), lastFrame);
                case "hurt" -> Math.min((int) (hurtElapsed
                        * frames.length / Player.HURT_ANIMATION_DURATION_MS), lastFrame);
                case "dash" -> Math.min((int) ((now - player.getDashStartTime())
                        * frames.length / Player.DASH_DURATION_MS), lastFrame);
                case "attack" -> Math.min((int) ((now - player.getAttackAnimationStartTime())
                        / frameDuration), lastFrame);
                default -> (int) ((now / frameDuration) % frames.length);
            };
            BufferedImage frame = frames[frameIndex];
            int referenceHeight = player.isDead() ? frames[0].getHeight() : frame.getHeight();
            float scale = (float) h / referenceHeight;
            int drawHeight = Math.round(frame.getHeight() * scale);
            int drawWidth = Math.round(frame.getWidth() * scale);
            int drawX = x + (w - drawWidth) / 2;
            int drawY = y + h - drawHeight;

            Rectangle feet = player.getHurtBounds();
            if (spriteKey.equals("player_bat")) {
                float[] bodyOffsets = switch (state) {
                    case "idle" -> BAT_IDLE_BODY_OFFSETS;
                    case "walk" -> BAT_WALK_BODY_OFFSETS;
                    case "attack" -> BAT_ATTACK_BODY_OFFSETS;
                    case "hurt" -> BAT_HURT_BODY_OFFSETS;
                    default -> null;
                };
                if (bodyOffsets != null && frameIndex < bodyOffsets.length) {
                    float bodyOffset = bodyOffsets[frameIndex] * drawHeight;
                    float bodyCenter = drawWidth / 2f + (player.isFacingLeft() ? -bodyOffset : bodyOffset);
                    drawX = Math.round(feet.x + feet.width / 2f - bodyCenter);
                }
            }
            int shadowW = Math.round(feet.width * 1.15f);
            int shadowH = Math.max(8, Math.round(shadowW * 0.35f));
            sprites.drawContactShadow(g2, feet.x + feet.width / 2, feet.y + feet.height + 2, shadowW, shadowH);

            if (player.isFacingLeft()) {
                g2.drawImage(frame, drawX + drawWidth, drawY, -drawWidth, drawHeight, null);
            } else {
                g2.drawImage(frame, drawX, drawY, drawWidth, drawHeight, null);
            }
        } else {
            g2.setColor(new Color(52, 152, 219));
            g2.fillOval(x, y, w, h);
        }
    }

    private void renderEnemy(Graphics2D g2, Enemy enemy) {
        int x = (int) enemy.getX();
        int y = (int) enemy.getY();
        int w = enemy.getWidth();
        int h = enemy.getHeight();
        String key = enemy.getSpriteKey();

        if (key != null) {
            String state = enemy.getRenderAnimState();
            BufferedImage[] frames = animations.getFrames(key + "." + state);
            if (frames == null) {
                frames = animations.getFrames(key + ".idle");
            }
            if (frames != null && frames.length > 0) {
                int frameIndex = enemy.resolveAnimFrameIndex(state, frames.length);
                BufferedImage frame = frames[frameIndex];
                Rectangle drawBounds = computeEnemySpriteBounds(enemy, frame);
                int drawX = drawBounds.x;
                int drawY = drawBounds.y;
                int drawWidth = drawBounds.width;
                int drawHeight = drawBounds.height;

                int shadowDrawW = Math.round(Math.max(w, drawWidth) * 0.65f);
                int shadowDrawH = Math.max(8, Math.round(shadowDrawW * 0.35f));
                sprites.drawContactShadow(g2, drawX + drawWidth / 2, y + h - 3, shadowDrawW, shadowDrawH);

                Composite previousComposite = g2.getComposite();
                if (enemy.isHitFlashing()) {
                    g2.setComposite(AlphaComposite.SrcOver.derive(0.55f));
                }
                if (enemy.getFacingX() >= 0) {
                    g2.drawImage(frame, drawX, drawY, drawWidth, drawHeight, null);
                } else {
                    g2.drawImage(frame, drawX + drawWidth, drawY, -drawWidth, drawHeight, null);
                }
                g2.setComposite(previousComposite);
                return;
            }
        }
        int shadowW = Math.round(w * 0.65f);
        int shadowH = Math.max(8, Math.round(shadowW * 0.35f));
        sprites.drawContactShadow(g2, x + w / 2, y + h - 3, shadowW, shadowH);
        g2.setColor(new Color(231, 76, 60));
        g2.fillOval(x, y, w, h);
        renderFacingMarker(g2, enemy);
    }

    /**
     * Computes consistent world-space draw bounds scaled against the enemy's {@code .idle}
     * reference height so tight-cropped death/fallen frames never enlarge abnormally.
     */
    public Rectangle computeEnemySpriteBounds(Enemy enemy, BufferedImage frame) {
        int x = (int) enemy.getX();
        int y = (int) enemy.getY();
        int w = enemy.getWidth();
        int h = enemy.getHeight();
        int refHeight = resolveReferenceFrameHeight(enemy.getSpriteKey(), frame);
        float scale = (float) h / Math.max(1, refHeight);
        int drawHeight = Math.max(1, Math.round(frame.getHeight() * scale));
        int drawWidth = Math.max(1, Math.round(frame.getWidth() * scale));
        int drawX = x + (w - drawWidth) / 2;
        int drawY = y + h - drawHeight;
        return new Rectangle(drawX, drawY, drawWidth, drawHeight);
    }

    private int resolveReferenceFrameHeight(String spriteKey, BufferedImage fallbackFrame) {
        if (spriteKey != null) {
            Integer cached = referenceFrameHeights.get(spriteKey);
            if (cached != null) {
                return cached;
            }
            BufferedImage[] idleFrames = animations.getFrames(spriteKey + ".idle");
            if (idleFrames != null && idleFrames.length > 0) {
                int maxIdleHeight = 0;
                for (BufferedImage idle : idleFrames) {
                    if (idle != null && idle.getHeight() > maxIdleHeight) {
                        maxIdleHeight = idle.getHeight();
                    }
                }
                if (maxIdleHeight > 0) {
                    referenceFrameHeights.put(spriteKey, maxIdleHeight);
                    return maxIdleHeight;
                }
            }
        }
        return fallbackFrame != null ? Math.max(1, fallbackFrame.getHeight()) : 1;
    }

    private static void renderFacingMarker(Graphics2D g2, Combatant combatant) {
        double centerX = combatant.getX() + combatant.getWidth() / 2.0;
        double centerY = combatant.getY() + combatant.getHeight() / 2.0;
        double markerOffset = Math.min(combatant.getWidth(), combatant.getHeight()) * 0.25;
        double markerCenterX = centerX + combatant.getFacingX() * markerOffset;
        double markerCenterY = centerY + combatant.getFacingY() * markerOffset;
        int eyeSize = Math.max(6, Math.min(combatant.getWidth(), combatant.getHeight()) / 5);
        int pupilSize = Math.max(3, eyeSize / 2);

        g2.setColor(Color.WHITE);
        g2.fillOval((int) Math.round(markerCenterX - eyeSize / 2.0),
                (int) Math.round(markerCenterY - eyeSize / 2.0), eyeSize, eyeSize);
        g2.setColor(Color.BLACK);
        g2.fillOval(
                (int) Math.round(markerCenterX + combatant.getFacingX() * eyeSize * 0.15 - pupilSize / 2.0),
                (int) Math.round(markerCenterY + combatant.getFacingY() * eyeSize * 0.15 - pupilSize / 2.0),
                pupilSize, pupilSize);
    }

    private static void renderBoss4SafeZone(Graphics2D g2, Boss4 b4) {
        if (!b4.isSafeZoneActive()) return;
        Color oldColor = g2.getColor();
        int r = (int) b4.getSafeZoneRadius();
        g2.setColor(new Color(100, 200, 255, 55));
        g2.fillOval((int) b4.getSafeZoneX() - r, (int) b4.getSafeZoneY() - r, r * 2, r * 2);
        g2.setColor(oldColor);
    }

    private static void renderBoss4ExposedAura(Graphics2D g2, Boss4 b4) {
        Color oldColor = g2.getColor();
        Stroke oldStroke = g2.getStroke();
        double pulse = 0.5 + 0.5 * Math.sin(GameClock.millis() / 110.0);
        int pad = 6 + (int) Math.round(4 * pulse);
        int x = (int) Math.round(b4.getX()) - pad;
        int y = (int) Math.round(b4.getY() + b4.getHeight() - 18) - pad / 2;
        int w = b4.getWidth() + pad * 2;
        int h = 22 + pad;
        g2.setColor(new Color(255, 200, 65, (int) Math.round(65 + 55 * pulse)));
        g2.fillOval(x, y, w, h);
        g2.setColor(new Color(255, 232, 120, 210));
        g2.setStroke(new BasicStroke(2f));
        g2.drawOval(x, y, w, h);
        g2.setStroke(oldStroke);
        g2.setColor(oldColor);
    }

    private static void renderBoss4WallShadow(Graphics2D g2, Boss4 b4) {
        Color oldColor = g2.getColor();
        int cx = (int) b4.getCenterX();
        int cy = (int) b4.getCenterY();
        int r = 24 + (int) (Math.sin(GameClock.millis() / 120.0) * 5);
        g2.setColor(new Color(15, 10, 25, 150));
        g2.fillOval(cx - r, cy - r, r * 2, r * 2);
        g2.setColor(new Color(90, 20, 40, 180));
        g2.drawOval(cx - r, cy - r, r * 2, r * 2);
        g2.setColor(oldColor);
    }

    private static void renderBoss4Arm(Graphics2D g2, Boss4 b4) {
        if (!b4.isArmActive()) return;
        Stroke oldStroke = g2.getStroke();
        Color oldColor = g2.getColor();
        int sx = (int) b4.getArmStartX();
        int sy = (int) b4.getArmStartY();
        int ex = (int) b4.getArmEndX();
        int ey = (int) b4.getArmEndY();
        g2.setColor(new Color(140, 40, 60, 180));
        g2.setStroke(new BasicStroke(12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(sx, sy, ex, ey);
        g2.setColor(new Color(25, 20, 35));
        g2.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.drawLine(sx, sy, ex, ey);
        g2.fillOval(ex - 10, ey - 10, 20, 20);
        g2.setStroke(oldStroke);
        g2.setColor(oldColor);
    }
}
