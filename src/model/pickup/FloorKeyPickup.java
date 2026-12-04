package model.pickup;

import map.WorldMap;
import model.player.Player;
import model.prop.RoomProp;
import model.weapon.Weapon;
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
        }
        return null;
    }
}
