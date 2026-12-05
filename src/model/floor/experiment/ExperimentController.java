package model.floor.experiment;

import audio.SoundId;
import audio.SoundService;
import map.Room;
import map.WorldMap;
import model.Enemy;
import model.creep.Duck;
import model.creep.Faceling;
import model.creep.Wretch;
import model.floor.FloorMechanic;
import model.pickup.Pickup;
import model.pickup.key.Floor3KeyPickup;
import model.player.Player;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** Coordinates the Floor 3 containment experiment, key insertion, and specimen escapes. */
public final class ExperimentController implements FloorMechanic {
    private final WorldMap world;
    private final Room specimenRoom;
    private final Room exitRoom;
    private final ExitTerminal terminal;
    private final List<SpecimenContainer> releaseOrder;
    private final Random random;
    private boolean carryingKey;

    public ExperimentController(WorldMap world, Room specimenRoom, Room exitRoom, ExitTerminal terminal,
                                List<SpecimenContainer> specimens, Random random) {
        this.world = world;
        this.specimenRoom = specimenRoom;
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

    public Room getSpecimenRoom() {
        return specimenRoom;
    }

    public Room getExitRoom() {
        return exitRoom;
    }

    public ExitTerminal getTerminal() {
        return terminal;
    }

    @Override
    public boolean handlesKeyProgression() {
        return true;
    }

    @Override
    public boolean spawnsFloorLoadout() {
        return true;
    }

    @Override
    public ProgressHudView getProgressHudView(Room room) {
        String progress = "Đã cắm " + getKeysInserted() + "/" + getKeysRequired();
        String carry = "Đang mang " + (carryingKey ? "1 chìa khóa" : "0 chìa khóa");
        String banner = null;
        if (room == specimenRoom) {
            banner = "Specimen Room · Phòng vật mẫu";
        } else if (room == exitRoom) {
            banner = terminal.isUnlocked() ? "ACCESS GRANTED" : "Phòng thoát hiểm";
        }
        return new ProgressHudView(progress, carry, banner);
    }

    @Override
    public ExitTerminalOverlay getExitTerminalOverlay(Room room) {
        if (room != exitRoom) {
            return null;
        }
        return new ExitTerminalOverlay(terminal.getProp(), getKeysInserted(), getKeysRequired(), terminal.isUnlocked());
    }

    @Override
    public boolean tryInteract(WorldMap world, Player player) {
        if (!tryInsertKey(player.getMovementBounds())) {
            return false;
        }
        player.startInteractAnimation();
        SoundService.play(world.isBossRoomUnlocked() ? SoundId.WORLD_DOOR_UNLOCK : SoundId.UI_CLICK);
        return true;
    }

    @Override
    public String getInteractionPrompt(WorldMap world, Room room, Rectangle playerBounds) {
        if (room == exitRoom && terminal.isNear(playerBounds) && !terminal.isUnlocked()) {
            return carryingKey ? "Cắm chìa khóa" : "Cần một chìa khóa để cắm";
        }
        return null;
    }

    @Override
    public String getPickupPrompt(Pickup pickup) {
        if (pickup instanceof Floor3KeyPickup && carryingKey) {
            return "Bạn đang mang một chìa khóa";
        }
        return FloorMechanic.super.getPickupPrompt(pickup);
    }

    public boolean tryInsertKey(Rectangle playerBounds) {
        if (world.getCurrentRoom() != exitRoom || !terminal.canInsertKey(carryingKey, playerBounds)) return false;

        int inserted = getKeysInserted();
        if (inserted < releaseOrder.size()) {
            SpecimenContainer specimen = releaseOrder.get(inserted);
            if (specimen.getType() != SpecimenType.DULLER && !spawnEscapee(specimen.getType())) return false;
            specimen.release(specimenRoom);
        }
        terminal.insertKey();
        carryingKey = false;
        if (terminal.isUnlocked()) world.unlockBossRoom();
        return true;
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
                room.closeDoors();
                return true;
            }
        }
        if (!candidates.isEmpty()) {
            Room fallbackRoom = candidates.get(0);
            Point center = fallbackRoom.getCenterSpawnPosition(enemy.getWidth(), enemy.getHeight());
            enemy.setX(center.x);
            enemy.setY(center.y);
            fallbackRoom.addEnemy(enemy);
            fallbackRoom.setCleared(false);
            fallbackRoom.closeDoors();
            return true;
        }
        return false;
    }
}
