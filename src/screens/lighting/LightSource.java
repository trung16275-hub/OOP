package screens.lighting;

import java.awt.Color;

public class LightSource {
    public enum Type {
        POINT,              // Circular glow (lanterns, orbs, player halo)
        FLUORESCENT_TUBE,   // Wide downward pool on North wall + floor
        OVERHEAD_PANEL,     // Oblique elliptical light pool from unseen ceiling panels
        FLASHLIGHT          // Directional cone attached to the player
    }

    private final Type type;
    private double worldX;
    private double worldY;
    private final float radius;
    private final Color tint;
    private final float baseIntensity; // 0.0f to 1.0f
    private double angle; // Direction in radians (0 = +X right)

    private boolean flickering;
    private int flickerTick;
    private float currentIntensity;

    public LightSource(Type type, double worldX, double worldY, float radius,
                       Color tint, float baseIntensity, boolean flickering) {
        this(type, worldX, worldY, radius, tint, baseIntensity, flickering, 0.0);
    }

    public LightSource(Type type, double worldX, double worldY, float radius,
                       Color tint, float baseIntensity, boolean flickering, double angle) {
        this.type = type;
        this.worldX = worldX;
        this.worldY = worldY;
        this.radius = radius;
        this.tint = tint;
        this.baseIntensity = Math.max(0f, Math.min(1f, baseIntensity));
        this.currentIntensity = this.baseIntensity;
        this.flickering = flickering;
        this.angle = angle;
    }

    public void update(double timeSeconds) {
        if (!flickering) {
            currentIntensity = baseIntensity;
            return;
        }
        // Deterministic-feeling fluorescent buzz/flicker wave
        flickerTick++;
        double wave = Math.sin(timeSeconds * 19.0 + worldX) * Math.cos(timeSeconds * 31.0 + worldY);
        if (wave > 0.88) {
            currentIntensity = baseIntensity * 0.25f; // brief dip
        } else if (wave > 0.72) {
            currentIntensity = baseIntensity * 0.7f;
        } else {
            currentIntensity = baseIntensity;
        }
    }

    public Type getType() { return type; }
    public double getWorldX() { return worldX; }
    public double getWorldY() { return worldY; }
    public float getRadius() { return radius; }
    public Color getTint() { return tint; }
    public float getCurrentIntensity() { return currentIntensity; }
    public double getAngle() { return angle; }

    public void setPosition(double worldX, double worldY) {
        this.worldX = worldX;
        this.worldY = worldY;
    }

    public void setAngle(double angle) {
        this.angle = angle;
    }
}
