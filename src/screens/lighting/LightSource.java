package screens.lighting;

import java.awt.Color;

public class LightSource {
    public enum Type {
        POINT,              // Circular glow (vending machines, void cracks, ambient accents)
        FLUORESCENT_TUBE,   // Wide downward pool on North wall + floor (Floors 1 & 3)
        BULKHEAD_AMBER,     // Industrial amber caged bulkhead lamp on North wall (Floor 2)
        BULKHEAD_RED,       // Emergency red bulkhead lamp on North wall (Floor 2 Boss / boss-approach)
        OVERHEAD_PANEL,     // Oblique elliptical light pool from unseen ceiling panels
        FLASHLIGHT          // Directional cone attached to the player
    }

    private final Type type;
    private double worldX;
    private double worldY;
    private final float radius;
    private Color tint;
    private float power = 1f;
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
        if (type == Type.BULKHEAD_RED) {
            // Subtle emergency alarm pulse on red industrial bulkhead lamps
            double pulse = 0.72 + 0.28 * Math.sin(timeSeconds * 3.4 + worldX * 0.02);
            currentIntensity = baseIntensity * (float) pulse;
            return;
        }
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
    public float getCurrentIntensity() { return currentIntensity * power; }
    public double getAngle() { return angle; }

    public void setTint(Color tint) {
        this.tint = tint;
    }

    public void setPower(float power) {
        this.power = Math.clamp(power, 0f, 1f);
    }

    public void setPosition(double worldX, double worldY) {
        this.worldX = worldX;
        this.worldY = worldY;
    }

    public void setAngle(double angle) {
        this.angle = angle;
    }
}
