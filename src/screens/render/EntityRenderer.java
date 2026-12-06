package screens.render;

import map.Room;
import model.combatant.Combatant;
import model.combatant.enemy.Enemy;
import model.combatant.Projectile;
import model.combatant.enemy.boss.Boss4;
import model.combatant.player.Player;
import model.prop.RoomProp;
import model.weapon.AlmondWater;
import model.weapon.Weapon;
import screens.assets.AnimationCatalog;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Draws actors and projectiles and keeps props and actors in the same depth order. */
final class EntityRenderer {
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

    private final AnimationCatalog animations = AnimationCatalog.getInstance();
    private final RoomRenderer roomRenderer;
    private final CombatEffectRenderer combatEffectRenderer;

    EntityRenderer(RoomRenderer roomRenderer, CombatEffectRenderer combatEffectRenderer) {
        this.roomRenderer = roomRenderer;
        this.combatEffectRenderer = combatEffectRenderer;
    }

    void renderEntitiesAndPropsYSorted(Graphics2D g2, Room room, Player player, long playerDeathElapsedMs) {
        record RenderEntry(int sortY, Runnable draw) {}
        List<RenderEntry> entries = new ArrayList<>();

        for (RoomProp prop : room.getProps()) {
            entries.add(new RenderEntry(prop.y() + prop.height(), () -> roomRenderer.renderProp(g2, prop)));
        }

        for (Enemy enemy : room.getEnemies()) {
            if (enemy == null || enemy.isRemovable()) {
                continue;
            }
            int sortY = (int) Math.round(enemy.getY() + enemy.getHeight());
            entries.add(new RenderEntry(sortY, () -> renderEnemyWithEffects(g2, enemy)));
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

        // The stable sort keeps props, enemies and the player in that order when their feet align.
        entries.sort(Comparator.comparingInt(RenderEntry::sortY));
        for (RenderEntry entry : entries) {
            entry.draw().run();
        }
    }

    void renderProjectiles(Graphics2D g2, List<Projectile> projectiles) {
        if (projectiles == null) return;
        for (Projectile projectile : projectiles) {
            if (projectile != null && projectile.isActive()) {
                Rectangle b = projectile.getBounds();
                roomRenderer.renderContactShadow(g2, b.x + b.width / 2, b.y + b.height + 16,
                        b.width + 4, Math.max(4, b.height / 2));
                if (projectile.getKind() == Projectile.Kind.ALMOND_WATER) {
                    BufferedImage bottle = roomRenderer.getCachedImage(AlmondWater.SPRITE_PATH);
                    if (bottle != null) {
                        g2.drawImage(bottle, b.x, b.y, b.width, b.height, null);
                        continue;
                    }
                }
                g2.setColor(new Color(255, 220, 90));
                g2.fillOval(b.x, b.y, b.width, b.height);
            }
        }
    }

    void renderEnemyProjectiles(Graphics2D g2, List<Projectile> enemyProjectiles) {
        if (enemyProjectiles == null) return;
        for (Projectile projectile : enemyProjectiles) {
            if (projectile == null || !projectile.isActive()) continue;
            Rectangle b = projectile.getBounds();
            if (projectile.getKind() == Projectile.Kind.BULLET) {
                g2.setColor(new Color(255, 220, 90));
                g2.fillOval(b.x, b.y, b.width, b.height);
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

    int getPlayerDeathDurationMs(Player player) {
        BufferedImage[] frames = animations.getFrames(getPlayerSpriteKey(player) + ".death");
        return frames == null ? 0 : frames.length * PLAYER_DEATH_FRAME_DURATION_MS;
    }

    private void renderPlayer(Graphics2D g2, Player player, long deathElapsedMs) {
        int x = (int) player.getX();
        int y = (int) player.getY();
        int w = player.getWidth();
        int h = player.getHeight();
        Weapon weapon = player.getCurrentWeapon();
        String spriteKey = getPlayerSpriteKey(player);
        String holdAnimKey = weapon != null ? weapon.getHoldAnimationKey() : null;
        long now = System.currentTimeMillis();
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

        long hurtStartTime = player.getHurtAnimationStartTime();
        if (hurtStartTime >= pickupStartTime && hurtStartTime < pickupEndTime) {
            hurtStartTime = pickupEndTime;
        }
        if (hurtStartTime >= interactStartTime && hurtStartTime < interactEndTime) {
            hurtStartTime = interactEndTime;
        }
        long hurtElapsed = now - hurtStartTime;
        String state;
        if (player.isDead()) {
            state = "death";
        } else if (pickupStartTime > 0 && now < pickupEndTime) {
            state = "pickup";
        } else if (interactStartTime > 0 && now >= interactStartTime && now < interactEndTime) {
            state = "interact";
        } else if (hurtStartTime > 0 && hurtElapsed >= 0 && hurtElapsed < Player.HURT_ANIMATION_DURATION_MS) {
            state = "hurt";
        } else if (player.isDashing()) {
            state = "dash";
        } else if (player.isAttacking()) {
            state = "attack";
        } else {
            state = player.isMoving() ? "walk" : "idle";
        }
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
            int frameIndex = switch (state) {
                case "death" -> (int) Math.min(deathElapsedMs / PLAYER_DEATH_FRAME_DURATION_MS, lastFrame);
                case "pickup" -> (int) ((now - pickupStartTime) / PLAYER_PICKUP_FRAME_DURATION_MS);
                case "interact" -> (int) ((now - interactStartTime) / PLAYER_INTERACT_FRAME_DURATION_MS);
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
            roomRenderer.renderContactShadow(g2, feet.x + feet.width / 2, feet.y + feet.height + 2, shadowW, shadowH);

            if (player.isFacingLeft()) {
                g2.drawImage(frame, drawX + drawWidth, drawY, -drawWidth, drawHeight, null);
            } else {
                g2.drawImage(frame, drawX, drawY, drawWidth, drawHeight, null);
            }
        } else {
            // Fallback when player sprite assets are unavailable.
            g2.setColor(new Color(52, 152, 219));
            g2.fillOval(x, y, w, h);
        }
    }

    private void renderEnemyWithEffects(Graphics2D g2, Enemy enemy) {
        if (!(enemy instanceof Boss4 duller)) {
            renderEnemy(g2, enemy);
            return;
        }

        combatEffectRenderer.renderBoss4SafeZone(g2, duller);
        combatEffectRenderer.renderBoss4ExposedRing(g2, duller);
        if (duller.isSubmergedInWall()) {
            combatEffectRenderer.renderBoss4WallShadow(g2, duller);
        } else {
            renderEnemy(g2, duller);
        }
        if (!duller.isStunned()) {
            combatEffectRenderer.renderBoss4Arm(g2, duller);
        }
    }

    private void renderEnemy(Graphics2D g2, Enemy enemy) {
        int x = (int) enemy.getX();
        int y = (int) enemy.getY();
        int w = enemy.getWidth();
        int h = enemy.getHeight();
        String key = enemy.getSpriteKey();

        int shadowW = Math.round(w * 0.65f);
        int shadowH = Math.max(8, Math.round(shadowW * 0.35f));
        roomRenderer.renderContactShadow(g2, x + w / 2, y + h - 3, shadowW, shadowH);

        if (key != null) {
            String state = enemy.getRenderAnimState();
            BufferedImage[] frames = animations.getFrames(key + "." + state);
            if (frames == null) {
                frames = animations.getFrames(key + ".idle");
            }
            if (frames != null && frames.length > 0) {
                int frameIndex = enemy.resolveAnimFrameIndex(state, frames.length);
                Composite previousComposite = g2.getComposite();
                if (enemy.isHitFlashing()) {
                    g2.setComposite(AlphaComposite.SrcOver.derive(0.55f));
                }
                if (enemy.getFacingX() >= 0) {
                    g2.drawImage(frames[frameIndex], x, y, w, h, null);
                } else {
                    g2.drawImage(frames[frameIndex], x + w, y, -w, h, null);
                }
                g2.setComposite(previousComposite);
                return;
            }
        }
        // Vẽ thân Enemy (khối đỏ)
        g2.setColor(new Color(231, 76, 60));
        g2.fillOval(x, y, w, h);
        renderFacingMarker(g2, enemy);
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
}
