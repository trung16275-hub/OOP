package screens.gameplay;

import map.Room;
import map.WorldMap;
import model.combatant.enemy.Enemy;
import model.combatant.Projectile;
import model.combatant.RoomEffect;
import model.combatant.player.Player;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

final class CombatController {
    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<Projectile> enemyProjectiles = new ArrayList<>();
    private final List<RoomEffect> roomEffects = new ArrayList<>();

    List<Projectile> getProjectiles() {
        return projectiles;
    }

    List<Projectile> getEnemyProjectiles() {
        return enemyProjectiles;
    }

    List<RoomEffect> getRoomEffects() {
        return roomEffects;
    }

    void clearRoomCombat(Player player) {
        projectiles.clear();
        enemyProjectiles.clear();
        roomEffects.clear();
        if (player != null) {
            player.getMovementEffects().clear();
        }
    }

    void addPlayerProjectile(Projectile projectile) {
        projectiles.add(projectile);
    }

    void updatePlayerProjectiles(Room room) {
        List<Enemy> enemies = room.getEnemies();
        Iterator<Projectile> iterator = projectiles.iterator();
        while (iterator.hasNext()) {
            Projectile projectile = iterator.next();
            projectile.update(room);
            for (Enemy enemy : enemies) {
                if (enemy != null && enemy.isTargetable() && projectile.isActive() && projectile.hits(enemy)) {
                    projectile.hitCombatant(enemy);
                    break;
                }
            }
            if (!projectile.isActive()) {
                iterator.remove();
            }
        }
        enemies.forEach(enemy -> enemy.applyKnockback(room));
    }

    boolean updateEnemiesAndEffects(WorldMap worldMap, Room room, Player player) {
        if (!updateEnemies(worldMap, room, player)) return false;

        updateEnemyProjectiles(room, player);
        updateRoomEffects(player);
        player.applyKnockback(room);
        return true;
    }

    private boolean updateEnemies(WorldMap worldMap, Room room, Player player) {
        List<Enemy> enemies = room.getEnemies();
        Iterator<Enemy> iterator = enemies.iterator();
        while (iterator.hasNext()) {
            Enemy enemy = iterator.next();
            if (enemy.isRemovable()) {
                room.getPickups().addAll(enemy.createDeathDrops(room));
                iterator.remove();
            }
        }

        boolean suppressAmbush = worldMap.getMechanic().suppressesAmbushEnemies(room);
        List<Enemy> enemiesToReplace = new ArrayList<>();
        for (Enemy enemy : enemies) {
            enemy.setAmbushSuppressed(suppressAmbush);
            if (enemy.isStunned()) continue;

            enemy.updateBehavior(player, room);
            if (player.isDead()) return false;

            enemy.updateAction(room, enemyProjectiles::add);
            if (enemy.shouldReplace()) {
                enemiesToReplace.add(enemy);
            } else {
                enemy.updateRoomEffects(roomEffects::add);
            }
        }

        for (Enemy enemy : enemiesToReplace) {
            enemies.remove(enemy);
            enemies.addAll(enemy.createReplacements(room));
        }
        return true;
    }

    private void updateEnemyProjectiles(Room room, Player player) {
        Iterator<Projectile> iterator = enemyProjectiles.iterator();
        while (iterator.hasNext()) {
            Projectile projectile = iterator.next();
            projectile.update(room);
            if (projectile.hits(player)) {
                projectile.hitPlayer(player);
            }
            if (!projectile.isActive()) {
                iterator.remove();
            }
        }
    }

    private void updateRoomEffects(Player player) {
        Iterator<RoomEffect> iterator = roomEffects.iterator();
        while (iterator.hasNext()) {
            RoomEffect effect = iterator.next();
            effect.update(player);
            if (effect.isExpired()) {
                iterator.remove();
            }
        }
    }
}
