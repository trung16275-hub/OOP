package model.creep;

/** Faceling dùng AI và chỉ số của Stalker cùng bộ sprite riêng. */
public final class Faceling extends Stalker {
    private static final int DEATH_FRAMES = 4;
    private static final long DEATH_FRAME_NANOS = 110_000_000L;

    private boolean deathStarted;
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
        if (wasAlive && isDead()) {
            deathStarted = true;
            deathStartedNanos = System.nanoTime();
        }
    }

    @Override
    public String getAnimState() {
        if (isDead()) {
            return "death";
        }
        String parentState = super.getAnimState();
        return "run".equals(parentState) ? "walk" : parentState;
    }

    @Override
    public int resolveAnimFrameIndex(String state, int frameCount) {
        if (!"death".equals(state) || !deathStarted) {
            return super.resolveAnimFrameIndex(state, frameCount);
        }
        long elapsed = Math.max(0L, System.nanoTime() - deathStartedNanos);
        return (int) Math.min(frameCount - 1, elapsed / DEATH_FRAME_NANOS);
    }

    @Override
    public boolean isRemovable() {
        return isDead() && (!deathStarted || System.nanoTime() - deathStartedNanos >= DEATH_FRAMES * DEATH_FRAME_NANOS);
    }
}
