package map;

import model.floor.FloorMechanic;
import model.floor.experiment.ExitTerminal;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

public class WorldMap {
    public static final int GRID_SIZE = 7;
    private final int keysRequired;

    private FloorTheme theme;
    private int keysCollected;

    private final Room[][] grid;
    private final List<Room> rooms;

    private Room currentRoom;
    private Room spawnRoom;

    private FloorMechanic mechanic = FloorMechanic.NONE;
    private boolean bossRoomUnlocked;
    private boolean floorCleared;
    private final List<String> unusedContainerNotes = new ArrayList<>(List.of("shift_log", "lost_memo"));

    public WorldMap(int floorLevel) {
        switch (floorLevel) {
            case 2 -> theme = FloorTheme.LEVEL_2_PIPEDREAM;
            case 3 -> theme = FloorTheme.LEVEL_3_OFFICE;
            default -> theme = FloorTheme.LEVEL_0_LOBBY;

        }
        this.keysRequired = theme == FloorTheme.LEVEL_3_OFFICE ? ExitTerminal.KEYS_REQUIRED : 3;
        this.keysCollected = 0;
        this.floorCleared = false;

        this.grid = new Room[GRID_SIZE][GRID_SIZE];
        this.rooms = new ArrayList<>();
    }
    /**
     * Thêm một phòng vào vị trí tọa độ (gx, gy) trên lưới 9x9.
     */
    public void addRoom(int gx, int gy, Room room) {
        if (gx < 0 || gx >= GRID_SIZE || gy < 0 || gy >= GRID_SIZE) {
            throw new IndexOutOfBoundsException(
                    String.format("Room coordinates (%d, %d) out of bounds for grid size (%d, %d)", gx, gy, GRID_SIZE, GRID_SIZE));
        }

        Room previous = grid[gx][gy];

        if (previous != null && previous != room) {
            rooms.remove(previous);
        }

        grid[gx][gy] = room;
        room.setGridX(gx);
        room.setGridY(gy);

        if (!rooms.contains(room)) {
            rooms.add(room);
        }

        if (room.getRoomType() == Room.RoomType.SPAWN) {
            this.spawnRoom = room;
            this.currentRoom = room;
        }
    }

    /**
     * Di chuyển nhân vật sang phòng kế tiếp theo hướng cửa bước vào.
     */
    public Room moveTo(Direction dir) {
        if (currentRoom == null || !currentRoom.hasDoor(dir)) {
            return currentRoom;
        }

        int targetX = currentRoom.getGridX() + dir.getDx();
        int targetY = currentRoom.getGridY() + dir.getDy();

        if (hasRoom(targetX, targetY) && (bossRoomUnlocked || !leadsToBoss(currentRoom, dir))) {
            Room nextRoom = grid[targetX][targetY];
            if (nextRoom.getRoomType() == Room.RoomType.BOSS && !isBossRoomUnlocked()) {
                return currentRoom;
            }
            this.currentRoom = nextRoom;

            return nextRoom;
        }

        return currentRoom;
    }

    public boolean hasRoom(int gx, int gy) {
        return gx >= 0 && gx < GRID_SIZE && gy >= 0 && gy < GRID_SIZE && grid[gx][gy] != null;
    }

    public Room getRoom(int gx, int gy) {
        if (gx < 0 || gx >= GRID_SIZE || gy < 0 || gy >= GRID_SIZE) {
            return null;
        }
        return grid[gx][gy];
    }

    public Room getUnlockedNeighbor(Room room, Direction direction) {
        // Cửa phòng chưa ghé có thể đang đóng dù không bị khóa.
        if (!room.hasDoor(direction) || room.isDoorLocked(direction)) return null;
        Room neighbor = getRoom(room.getGridX() + direction.getDx(), room.getGridY() + direction.getDy());
        Direction reverse = direction.opposite();
        if (neighbor == null || !neighbor.hasDoor(reverse) || neighbor.isDoorLocked(reverse)) return null;
        return neighbor;
    }

    public int getFloorLevel() {
        return theme.getFloorLevel();
    }

    public List<Room> getRooms () {
        return rooms;
    }

    public Room getCurrentRoom() {
        return currentRoom;
    }

    public void setCurrentRoom(Room room) {
        this.currentRoom = room;
    }

    public FloorTheme getTheme() {
        return theme;
    }

    public Room getSpawnRoom() {
        if (spawnRoom == null) {
            for (Room r : rooms) {
                if (r.getRoomType() == Room.RoomType.SPAWN) {
                    spawnRoom = r;
                    break;
                }
            }
        }
        return spawnRoom;
    }

    public Room getBossRoom() {
        for (Room r : rooms) {
            if (r.getRoomType() == Room.RoomType.BOSS) return r;
        }
        return null;
    }

    public void setFloorCleared (boolean floorCleared) { this.floorCleared = floorCleared; }
    public boolean isFloorCleared () { return floorCleared; }

    public List<String> getUnusedContainerNotes() {
        return unusedContainerNotes;
    }

    /** Returns whether collecting this key unlocked the boss room. */
    public boolean collectKey() {
        if (!mechanic.handlesKeyProgression() && keysCollected < keysRequired) {
            keysCollected++;
            if (keysCollected == keysRequired && !bossRoomUnlocked) {
                unlockBossRoom();
                return true;
            }
        }
        return false;
    }

    public int getKeysCollected() { return keysCollected; }

    public int getKeysRequired() { return keysRequired; }

    public boolean isBossRoomUnlocked() {
        return bossRoomUnlocked;
    }

    public FloorMechanic getMechanic() {
        return mechanic;
    }

    public void setMechanic(FloorMechanic mechanic) {
        this.mechanic = mechanic != null ? mechanic : FloorMechanic.NONE;
    }

    public boolean leadsToBoss(Room room, Direction dir) {
        if (room == null || dir == null) return false;
        Room neighbor = getRoom(room.getGridX() + dir.getDx(), room.getGridY() + dir.getDy());
        return neighbor != null && neighbor.getRoomType() == Room.RoomType.BOSS;
    }

    public boolean isConnectedToBoss (Room room) {
        if (room == null) return false;
        for (Direction dir : room.getDoors().keySet()) {
            if (leadsToBoss(room, dir)) {
                return true;
            }
        }
        return false;
    }

    public boolean isNearLockedBossDoor(Rectangle playerBounds) {
        if (bossRoomUnlocked || currentRoom == null) return false;
        for (Direction dir : currentRoom.getDoors().keySet()) {
            if (leadsToBoss(currentRoom, dir) && currentRoom.isNearDoor(dir, playerBounds)) {
                return true;
            }
        }
        return false;
    }

    public void unlockBossRoom() {
        this.bossRoomUnlocked = true;
        Room bossRoom = getBossRoom();
        if (bossRoom == null) return;
        for (Direction dir : Direction.values()) {
            Room neighbor = getRoom(bossRoom.getGridX() + dir.getDx(), bossRoom.getGridY() + dir.getDy());
            Direction doorToBoss = dir.opposite();
            if (neighbor != null && bossRoom.hasDoor(dir) && neighbor.hasDoor(doorToBoss)) {
                neighbor.unlockDoor(doorToBoss);
                if (neighbor.isCleared()) {
                    neighbor.carveDoor(doorToBoss, true);
                }
            }
        }
    }

    public void setSpawnRoom(Room spawnRoom) {
        this.spawnRoom = spawnRoom;
    }

    public boolean hasVisitedNeighbor (int gx, int gy) {
        for (Direction dir : Direction.values()) {
            int nx = gx + dir.getDx();
            int ny = gy + dir.getDy();

            if (nx >= 0 && nx < WorldMap.GRID_SIZE && ny >= 0 && ny < WorldMap.GRID_SIZE) {
                Room neighbor = getRoom(nx, ny);
                if (neighbor != null && neighbor.isVisited()) {
                    return true;
                }
            }

        }

        return false;
    }
}
