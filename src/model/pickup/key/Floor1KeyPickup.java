package model.pickup.key;

import map.FloorTheme;
import map.Room;
import map.WorldMap;
import model.creep.Howler;
import model.player.Player;
import model.prop.RoomProp;
import java.awt.Point;
import java.util.List;

public final class Floor1KeyPickup extends KeyPickup {
    private static final int MAX_RELOCATIONS = 1;

    private int relocationCount;

    public Floor1KeyPickup(int x, int y, WorldMap world) {
        this(new RoomProp("/pickups/key_floor1_keycard.png", x, y, 25, 17, false), world);
    }

    public Floor1KeyPickup(RoomProp prop, WorldMap world) {
        super(prop, world);
    }

    public boolean canRelocate() {
        return !isCollected() && relocationCount < MAX_RELOCATIONS;
    }

    public void relocateTo(int x, int y) {
        if (!canRelocate()) return;
        prop = new RoomProp(prop.spriteKey(), x, y, prop.width(), prop.height(), prop.solid());
        relocationCount++;
    }

    @Override
    public String prompt() { return "Nhặt thẻ khóa"; }

    @Override
    protected void onCollected(Player player) {
        Room room = world.getCurrentRoom();
        if (world.getTheme() == FloorTheme.LEVEL_0_LOBBY && room != null
                && room.getRoomType() == Room.RoomType.NORMAL) {
            spawnHowlers(room, player, world.getKeysCollected());
        }
    }

    private void spawnHowlers(Room room, Player player, int count) {
        List<Point> pillars = room.getPillarCenters();
        if (pillars.isEmpty()) {
            Point center = room.getCenterSpawnPosition(0, 0);
            pillars = List.of(center);
        }
        boolean spawnedAny = false;
        for (int i = 0; i < count; i++) {
            Point pillar = pillars.get(i % pillars.size());
            Howler howler = new Howler(true);
            double angle = Math.atan2(player.getCenterY() - pillar.y, player.getCenterX() - pillar.x);
            double preferredX = pillar.x + Math.cos(angle) * Room.TILE_SIZE - howler.getWidth() / 2.0;
            double preferredY = pillar.y + Math.sin(angle) * Room.TILE_SIZE - howler.getHeight() / 2.0;
            Point spot = room.findFreePosition(howler, preferredX, preferredY, List.of(player));
            if (spot != null) {
                howler.setX(spot.x);
                howler.setY(spot.y);
                room.addEnemy(howler);
                room.setCleared(false);
                spawnedAny = true;
            }
        }
        if (spawnedAny) {
            room.closeDoors();
        }
    }
}
