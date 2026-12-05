package model.floor.experiment;

import map.Direction;
import map.FloorTheme;
import map.Room;
import map.TileType;
import model.combatant.enemy.Enemy;
import model.combatant.enemy.boss.Boss4;
import model.combatant.player.Player;
import screens.lighting.LightSource;

import java.awt.Color;
import java.util.List;
import java.util.Random;

/** Controls the doors and emergency lighting during the Floor 3 boss encounter. */
final class DullerRoomController {
    private enum Phase { NORMAL, WARNING, BLACKOUT, RECOVERY }

    private static final Color EMERGENCY_TINT = new Color(255, 55, 48);
    private static final Color EMERGENCY_AMBIENT = new Color(34, 4, 8, 205);
    private static final double WARNING_SECONDS = 2.0;
    private static final double RECOVERY_SECONDS = 2.0;

    private final Room room;
    private final Random random;
    private final List<LightSource> lamps;
    private Boss4 activeBoss;
    private Phase phase;
    private double elapsed;
    private double duration;
    private boolean finalPhase;

    DullerRoomController(Room room, Random random) {
        this.room = room;
        this.random = random;
        float tile = Room.TILE_SIZE;
        lamps = List.of(
                createLamp(room.getWidth() * tile * 0.28, 6 * tile),
                createLamp(room.getWidth() * tile * 0.72, 6 * tile),
                createLamp(room.getWidth() * tile * 0.28, 13 * tile),
                createLamp(room.getWidth() * tile * 0.72, 13 * tile));
        lamps.forEach(room::addLight);
    }

    private static LightSource createLamp(double x, double y) {
        return new LightSource(LightSource.Type.POINT, x, y, 228f,
                FloorTheme.LEVEL_3_OFFICE.getLightTint(), 0.88f, false);
    }

    void onRoomEntered(Room currentRoom, Player player) {
        if (currentRoom != room || activeBoss != null) return;
        for (Enemy enemy : room.getEnemies()) {
            if (enemy instanceof Boss4 boss && !boss.isDead()) {
                activeBoss = boss;
                break;
            }
        }
        if (activeBoss == null) return;

        sealSouthEntrance(player);
        finalPhase = isLowHealth();
        enter(Phase.NORMAL, normalDuration());
        for (LightSource lamp : lamps) {
            lamp.setTint(EMERGENCY_TINT);
        }
        updateLamps();
    }

    private void sealSouthEntrance(Player player) {
        room.closeDoors();
        int hallwayY = room.getHeight() - room.getPadY() - 2;
        double clearance = hallwayY * Room.TILE_SIZE - player.getMovementBounds().getMaxY() - 2;
        if (clearance < 0) {
            player.setY(player.getY() + clearance);
            player.syncFlashlightPosition();
        }
        // Duller's wall movement follows the floor perimeter. Seal the door corridor
        // at the inner wall so the closed hallway does not extend that perimeter.
        int doorX = room.getDoorOffset(Direction.SOUTH);
        for (int x = doorX - 1; x <= doorX + 1; x++) {
            room.setTile(x, hallwayY, TileType.WALL);
        }
    }

    void update(Room currentRoom, double seconds) {
        if (activeBoss == null || currentRoom != room) return;
        if (activeBoss.isDead()) {
            activeBoss.setBlackoutPursuit(false);
            activeBoss = null;
            for (LightSource lamp : lamps) {
                lamp.setTint(FloorTheme.LEVEL_3_OFFICE.getLightTint());
                lamp.setPower(1f);
            }
            return;
        }
        if (!finalPhase && isLowHealth()) {
            finalPhase = true;
            if (phase == Phase.NORMAL) {
                duration = Math.min(duration, elapsed + normalDuration());
            } else if (phase == Phase.BLACKOUT) {
                duration = blackoutDuration();
            }
        }
        if (Double.isFinite(seconds) && seconds > 0) {
            elapsed += seconds;
            while (elapsed >= duration) {
                double carry = elapsed - duration;
                switch (phase) {
                    case NORMAL -> enter(Phase.WARNING, WARNING_SECONDS);
                    case WARNING -> enter(Phase.BLACKOUT, blackoutDuration());
                    case BLACKOUT -> enter(Phase.RECOVERY, RECOVERY_SECONDS);
                    case RECOVERY -> enter(Phase.NORMAL, normalDuration());
                }
                elapsed = carry;
            }
        }
        updateLamps();
    }

    Color getAmbientOverride(Room currentRoom) {
        if (currentRoom != room || activeBoss == null) return null;
        if (phase == Phase.BLACKOUT) return Color.BLACK;
        return EMERGENCY_AMBIENT;
    }

    private boolean isLowHealth() {
        return activeBoss.getHp() <= 0.30 * activeBoss.getMaxHp();
    }

    private double normalDuration() {
        return finalPhase ? random.nextDouble(8.0, 12.0) : random.nextDouble(15.0, 25.0);
    }

    private double blackoutDuration() {
        return finalPhase ? 6.0 : 4.0;
    }

    private void enter(Phase next, double seconds) {
        phase = next;
        duration = seconds;
        elapsed = 0.0;
        activeBoss.setBlackoutPursuit(next == Phase.BLACKOUT);
    }

    private void updateLamps() {
        for (int i = 0; i < lamps.size(); i++) {
            float power = switch (phase) {
                case NORMAL -> finalPhase && ((int) (elapsed * 8) + 3 * i) % 19 < 3 ? 0.24f : 1f;
                case WARNING -> (int) (elapsed * 6) % 2 == 0 ? 1f : 0.12f;
                case BLACKOUT -> 0f;
                case RECOVERY -> (float) Math.clamp(elapsed / RECOVERY_SECONDS * lamps.size() - i, 0.0, 1.0);
            };
            lamps.get(i).setPower(power);
        }
    }
}
