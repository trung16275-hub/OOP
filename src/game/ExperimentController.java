package game;

import map.Room;
import map.WorldMap;
import model.Enemy;
import model.creep.Duck;
import model.creep.Faceling;
import model.creep.Wretch;
import model.prop.SpecimenContainer;
import model.prop.SpecimenType;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public final class ExperimentController {
    private final WorldMap world;
    private final Room exitRoom;
    private final ExitTerminal terminal;
    private final List<SpecimenContainer> releaseOrder;
    private final Random random;
    private boolean carryingKey;

    public ExperimentController(WorldMap world, Room exitRoom, ExitTerminal terminal,
                                List<SpecimenContainer> specimens, Random random) {
        this.world = world;
        this.exitRoom = exitRoom;
        this.terminal = terminal;
        this.random = random;

        // Chốt thứ tự một lần lúc tạo tầng; Duller luôn ra trước.
        List<SpecimenContainer> order = new ArrayList<>(specimens);
        Collections.shuffle(order, random);
        order.sort(Comparator.comparing(container -> container.getType() != SpecimenType.DULLER));
        releaseOrder = List.copyOf(order);
    }

    public boolean tryCarryKey() {
        if (carryingKey || terminal.isUnlocked()) return false;
        carryingKey = true;
        return true;
    }

    public boolean isCarryingKey() {
        return carryingKey;
    }

    public int getKeysInserted() {
        return terminal.getKeysInserted();
    }

    public int getKeysRequired() {
        return ExitTerminal.KEYS_REQUIRED;
    }

    public Room getExitRoom() {
        return exitRoom;
    }

    public ExitTerminal getTerminal() {
        return terminal;
    }

    public boolean tryInsertKey(Rectangle playerBounds) {
        if (world.getCurrentRoom() != exitRoom || !terminal.canInsertKey(carryingKey, playerBounds)) return false;

        SpecimenContainer specimen = releaseOrder.get(getKeysInserted());
        if (specimen.getType() != SpecimenType.DULLER && !spawnEscapee(specimen.getType())) return false;

        // Mỗi lần cắm khóa chuyển đúng một buồng sang trạng thái vỡ, kể cả khi ở xa.
        terminal.insertKey();
        carryingKey = false;
        specimen.release();
        if (terminal.isUnlocked()) world.unlockBossRoom();
        return true;
    }

    public void update(long nowNanos) {
        for (SpecimenContainer container : releaseOrder) {
            container.update(nowNanos);
        }
    }

    private boolean spawnEscapee(SpecimenType type) {
        Enemy enemy = switch (type) {
            case FACELING -> new Faceling();
            case WRETCH -> new Wretch();
            case DUCK -> new Duck();
            case DULLER -> throw new IllegalArgumentException("Duller thuộc phòng boss");
        };

        // Sau khi xáo thứ tự, đưa phòng đã khám phá lên trước và giữ lối đi đến các khóa còn lại.
        List<Room> candidates = new ArrayList<>();
        for (Room room : world.getRooms()) {
            if (room != exitRoom && room.getRoomType() == Room.RoomType.NORMAL) candidates.add(room);
        }
        Collections.shuffle(candidates, random);
        candidates.sort(Comparator.comparing(Room::isVisited).reversed());
        for (Room room : candidates) {
            Point center = room.getCenterSpawnPosition(enemy.getWidth(), enemy.getHeight());
            Point spawn = room.findFreePosition(enemy, center.x, center.y, List.of());
            if (spawn != null) {
                enemy.setX(spawn.x);
                enemy.setY(spawn.y);
                room.addEnemy(enemy);
                room.setCleared(false);
                return true;
            }
        }
        return false;
    }
<<<<<<< HEAD
}
=======
}
>>>>>>> origin/floor3_ver1
