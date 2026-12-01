package story;

import java.util.List;

/**
 * Pure state machine driving playback and typewriter reveal for a linear cutscene.
 */
public class CutscenePlayer {
    public static final double DEFAULT_CHARS_PER_SECOND = 48.0;

    private final List<CutsceneLine> lines;
    private final double charsPerSecond;

    private int currentIndex;
    private double revealedChars;
    private boolean finished;

    /**
     * Creates a cutscene player using the default typewriter speed.
     *
     * @param lines ordered list of dialogue slides
     */
    public CutscenePlayer(List<CutsceneLine> lines) {
        this(lines, DEFAULT_CHARS_PER_SECOND);
    }

    /**
     * Creates a cutscene player with a custom typewriter speed.
     *
     * @param lines          ordered list of dialogue slides
     * @param charsPerSecond character reveal rate (must be positive)
     */
    public CutscenePlayer(List<CutsceneLine> lines, double charsPerSecond) {
        if (charsPerSecond <= 0) {
            throw new IllegalArgumentException("charsPerSecond must be positive");
        }
        this.lines = lines == null ? List.of() : List.copyOf(lines);
        this.charsPerSecond = charsPerSecond;
        this.finished = this.lines.isEmpty();
    }

    /**
     * Advances the typewriter reveal for the current slide.
     *
     * @param dtSeconds elapsed time in seconds
     */
    public void update(double dtSeconds) {
        if (finished || dtSeconds <= 0) {
            return;
        }
        int totalLength = getCurrentLine().text().length();
        if (revealedChars < totalLength) {
            revealedChars = Math.min(totalLength, revealedChars + charsPerSecond * dtSeconds);
        }
    }

    /**
     * Snaps the current slide to full text if still typing; otherwise advances to the next slide.
     * Marks the cutscene finished when advancing past the last slide.
     */
    public void advance() {
        if (finished) {
            return;
        }
        int totalLength = getCurrentLine().text().length();
        if ((int) revealedChars < totalLength) {
            revealedChars = totalLength;
            return;
        }
        if (currentIndex + 1 < lines.size()) {
            currentIndex++;
            revealedChars = 0;
        } else {
            finished = true;
        }
    }

    /**
     * Immediately skips the remainder of the cutscene.
     */
    public void skip() {
        finished = true;
    }

    /**
     * @return {@code true} when all slides have completed or the cutscene was skipped
     */
    public boolean isFinished() {
        return finished;
    }

    /**
     * @return {@code true} when all characters of the active slide are visible
     */
    public boolean isLineFullyRevealed() {
        if (finished) {
            return true;
        }
        return (int) revealedChars >= getCurrentLine().text().length();
    }

    /**
     * @return current slide, or {@code null} when the script is empty
     */
    public CutsceneLine getCurrentLine() {
        if (lines.isEmpty()) {
            return null;
        }
        return lines.get(currentIndex);
    }

    /**
     * @return visible substring of the current slide according to typewriter progress
     */
    public String getVisibleText() {
        CutsceneLine line = getCurrentLine();
        if (line == null) {
            return "";
        }
        int count = Math.min(line.text().length(), Math.max(0, (int) revealedChars));
        return line.text().substring(0, count);
    }

    /**
     * @return zero-based index of the current slide
     */
    public int getCurrentIndex() {
        return currentIndex;
    }

    /**
     * @return total number of slides in the cutscene
     */
    public int getTotalLines() {
        return lines.size();
    }
}
