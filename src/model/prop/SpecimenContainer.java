package model.prop;

import java.awt.Rectangle;
import java.util.concurrent.TimeUnit;

/** Prop buồng kính giữ trạng thái và hoạt ảnh của một vật mẫu. */
public final class SpecimenContainer {
    private static final int IDLE_FRAME_MS = 150;
    private static final int IDLE_FRAME_COUNT = 10;
    private static final int BROKEN_FRAME_MS = 140;
    private static final String BROKEN_SPRITE = "/testingenemies/floor3/broken_container.gif";

    private final SpecimenType type;
    private final Rectangle bounds;
    private ContainerState state = ContainerState.CONTAINED;
    private long animationStartNanos = Long.MIN_VALUE;
    private long animationElapsedMs;

    public SpecimenContainer(SpecimenType type, int x, int y, int width, int height) {
        this.type = type;
        bounds = new Rectangle(x, y, width, height);
    }

    public SpecimenType getType() {
        return type;
    }

    public Rectangle getBounds() {
        return new Rectangle(bounds);
    }

    public boolean collidesWith(Rectangle other) {
        return bounds.intersects(other);
    }

    public ContainerState getState() {
        return state;
    }

    public int getIdleFrame() {
        return state == ContainerState.CONTAINED
                ? (int) ((animationElapsedMs / IDLE_FRAME_MS) % IDLE_FRAME_COUNT) : 0;
    }

    public String getIdleSpritePath() {
        return type.getIdleSpritePath();
    }

    public String getBrokenSpritePath() {
        return BROKEN_SPRITE;
    }

    public int getBrokenFrame(int frameCount) {
        return (int) ((animationElapsedMs / BROKEN_FRAME_MS) % Math.max(1, frameCount));
    }

    public void update(long nowNanos) {
        if (animationStartNanos == Long.MIN_VALUE) animationStartNanos = nowNanos;
        animationElapsedMs = TimeUnit.NANOSECONDS.toMillis(nowNanos - animationStartNanos);
    }

    public void release() {
        if (state == ContainerState.BROKEN) return;
        state = ContainerState.BROKEN;
        // Hoạt ảnh vỡ chạy riêng, còn kích thước và phần cản vẫn giống trước.
        animationStartNanos = Long.MIN_VALUE;
        animationElapsedMs = 0;
    }
}
