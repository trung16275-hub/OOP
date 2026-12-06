package screens.gameplay;

import audio.SoundId;
import audio.SoundService;
import map.Direction;
import map.FloorTheme;
import map.MapGenerator;
import map.Room;
import map.TileType;
import map.WorldMap;
import model.combatant.enemy.Enemy;
import model.pickup.StartingLoadout;
import model.combatant.player.Player;
import model.weapon.Weapon;

import java.awt.Point;
import java.util.List;

/** Handles floor generation, room transitions, and room completion. */
final class RoomController {
    private static final FloorTheme STARTING_FLOOR = FloorTheme.LEVEL_0_LOBBY;
    private static final int ROOMS_PER_FLOOR = 8;
    private static final long PORTAL_ARM_DELAY_NANOS = 1_300_000_000L;

    private final MapGenerator mapGenerator = new MapGenerator();
    private WorldMap worldMap;
    private Room room;
    private int currentFloor = STARTING_FLOOR.getFloorLevel();
    private long portalArmedAtNanos;

    Room getRoom() {
        return room;
    }

    WorldMap getWorldMap() {
        return worldMap;
    }

    void resetFloor() {
        currentFloor = STARTING_FLOOR.getFloorLevel();
        portalArmedAtNanos = 0L;
    }

    void exitFloor(Player player) {
        if (worldMap != null && player != null) {
            worldMap.getMechanic().onFloorExit(player);
        }
    }

    void generateFloor(Player player) {
        portalArmedAtNanos = 0L;
        worldMap = mapGenerator.generateFloor(currentFloor, ROOMS_PER_FLOOR);
        room = worldMap.getSpawnRoom();
        if (room != null) {
            room.setPlayer(player);
        }
    }

    void placePlayerInSpawnRoom(Player player, List<Weapon> weapons) {
        if (room == null) {
            return;
        }
        room.setVisited(true);
        Point position = room.getCenterSpawnPosition(player.getWidth(), player.getHeight());
        player.setX(position.x);
        player.setY(position.y);
        player.syncFlashlightPosition();
        if (worldMap.getMechanic().spawnsFloorLoadout()) {
            room.getPickups().addAll(StartingLoadout.createFloorLoadout(player, weapons, currentFloor));
        }
    }

    void updateFloorAmbient() {
        if (worldMap == null) {
            return;
        }
        SoundId floorAmbient = switch (worldMap.getTheme()) {
            case LEVEL_0_LOBBY -> SoundId.AMBIENT_FLOOR_1;
            case LEVEL_2_PIPEDREAM -> SoundId.AMBIENT_FLOOR_2;
            case LEVEL_3_OFFICE -> SoundId.AMBIENT_FLOOR_3;
        };
        SoundService.setAmbient(floorAmbient);
    }

    void updateRoomAmbientOverlay() {
        if (room != null && room.getRoomType() == Room.RoomType.BOSS && !room.getEnemies().isEmpty()) {
            SoundService.setOverlayAmbient(SoundId.AMBIENT_BOSS_TENSION);
        } else {
            SoundService.setOverlayAmbient(null);
        }
    }

    boolean tryChangeRoom(Player player, double previousX, double previousY) {
        Direction direction = room.checkDoorTrigger(player.getMovementBounds());
        if (direction == null) {
            return false;
        }

        Room destination = worldMap.getRoom(room.getGridX() + direction.getDx(),
                room.getGridY() + direction.getDy());
        if (destination == null || !worldMap.getMechanic().canEnterRoom(destination, direction, player)) {
            player.setX(previousX);
            player.setY(previousY);
            player.syncFlashlightPosition();
            return false;
        }

        Room nextRoom = worldMap.moveTo(direction);
        if (nextRoom == room) {
            return false;
        }

        room = nextRoom;
        room.setPlayer(player);
        room.setVisited(true);
        Point position = room.getDoorSpawnPosition(direction);
        player.setX(position.x);
        player.setY(position.y);
        player.syncFlashlightPosition();
        return true;
    }

    void notifyRoomEntered(Player player) {
        worldMap.getMechanic().onRoomEntered(room, player);
        room.getEnemies().forEach(Enemy::onRoomEntered);
    }

    void updateClearState() {
        if (room == null || !room.getEnemies().isEmpty()) {
            return;
        }

        boolean wasCleared = room.isCleared();
        room.setCleared(true);
        room.openDoors();
        if (!wasCleared) {
            SoundService.play(SoundId.WORLD_DOOR_UNLOCK);
        }

        if (room.getRoomType() == Room.RoomType.BOSS && !worldMap.isFloorCleared()) {
            room.spawnPortal();
            worldMap.setFloorCleared(true);
            portalArmedAtNanos = System.nanoTime() + PORTAL_ARM_DELAY_NANOS;
            SoundService.setOverlayAmbient(null);
            SoundService.play(SoundId.WORLD_PORTAL_SPAWN);
        }
    }

    boolean isPlayerOnPortal(Player player) {
        if (!worldMap.isFloorCleared() || System.nanoTime() < portalArmedAtNanos) {
            return false;
        }
        int tileX = (int) player.getCenterX() / Room.TILE_SIZE;
        int tileY = (int) player.getCenterY() / Room.TILE_SIZE;
        return room.getTile(tileX, tileY) == TileType.PORTAL;
    }

    boolean advanceFloor() {
        if (currentFloor >= FloorTheme.LEVEL_3_OFFICE.getFloorLevel()) {
            return false;
        }
        currentFloor++;
        return true;
    }
}
