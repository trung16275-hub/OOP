package model.pickup;

import map.FloorTheme;
import map.Room;
import map.WorldMap;
import model.creep.Howler;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;
import java.awt.Point;
import java.util.List;

public final class FloorKeyPickup implements Pickup {
    private static final int MAX_RELOCATIONS = 2;

    private final WorldMap world;
    private RoomProp prop;
    private boolean collected;
    private int relocationCount;

    public FloorKeyPickup(int x, int y, WorldMap world) {
        this(new RoomProp("/pickups/key_floor1_keycard.png", x, y, 25, 17, false), world);
    }

    public FloorKeyPickup(RoomProp prop, WorldMap world) {
        this.prop = prop;
        this.world = world;
    }

    @Override
    public RoomProp prop() { return prop; }

    public boolean canRelocate() {
        return !collected && relocationCount < MAX_RELOCATIONS;
    }

    public void relocateTo(int x, int y) {
        if (!canRelocate()) return;
        prop = new RoomProp(prop.spriteKey(), x, y, prop.width(), prop.height(), prop.solid());
        relocationCount++;
    }

    @Override
    public String prompt() { return "Nhặt thẻ khóa"; }

    @Override
    public Pickup collect(Player player, List<Weapon> weapons) {
        if (!collected) {
            collected = true;
            world.collectKey();
            Room room = world.getCurrentRoom();
            if (world.getTheme() == FloorTheme.LEVEL_0_LOBBY && room != null
                    && room.getRoomType() == Room.RoomType.NORMAL) {
                spawnHowlers(room, player, Math.max(0, 2 * world.getKeysCollected() - 1));
            }
        }
        return null;
    }

    private void spawnHowlers(Room room, Player player, int count) {
        List<Point> pillars = room.getPillarCenters();
        if (pillars.isEmpty()) {
            Point center = room.getCenterSpawnPosition(0, 0);
            pillars = List.of(center);
        }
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
            }
        }
    }
}
