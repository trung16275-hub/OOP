package model.combatant;

import java.awt.Graphics2D;
import model.combatant.player.Player;

public interface RoomEffect {
    void update(Player player);
    boolean isExpired();
    void render(Graphics2D graphics);
}
