package model;

import model.player.Player;

import java.awt.Rectangle;

/** Temporary or persistent area effect living inside a room. */
public interface RoomEffect {
    void update(Player player);

    boolean isExpired();

    /** Returns the world-space bounds of this effect for rendering and collision checks. */
    Rectangle getBounds();
}
