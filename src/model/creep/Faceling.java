package model.creep;

/** Faceling dùng AI và chỉ số của Stalker cùng bộ sprite riêng. */
public final class Faceling extends Stalker {
    private static final int DEATH_FRAMES = 4;
    private static final long DEATH_FRAME_NANOS = 110_000_000L;

    private long deathStartedNanos;

    @Override
    public String getName() {
        return "Faceling";
    }

    @Override
    public String getSpriteKey() {
        return "faceling";
    }

    @Override
    public void takeDamage(int damage) {
        boolean wasAlive = !isDead();
        super.takeDamage(damage);
        if (wasAlive && isDead()) deathStartedNanos = System.nanoTime();
    }

    @Override
    public String getAnimState() {
        return isDead() ? "death" : super.getAnimState();
    }

    @Override
    public int resolveAnimFrameIndex(String state, int frameCount) {
        if (!"death".equals(state)) return super.resolveAnimFrameIndex(state, frameCount);
        return (int) Math.min(frameCount - 1, (System.nanoTime() - deathStartedNanos) / DEATH_FRAME_NANOS);
    }

    @Override
    public boolean isRemovable() {
        return isDead() && System.nanoTime() - deathStartedNanos >= DEATH_FRAMES * DEATH_FRAME_NANOS;
    }
}
