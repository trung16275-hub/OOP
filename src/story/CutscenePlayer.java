package story;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure state machine driving playback, typewriter reveal, label jumps, and choice selection
 * for a visual-novel cutscene.
 */
public class CutscenePlayer {
    public static final double DEFAULT_CHARS_PER_SECOND = 48.0;
    public static final String DEFAULT_OUTCOME = "continue";

    private final List<CutsceneLine> lines;
    private final Map<String, Integer> labelToIndex = new HashMap<>();
    private final double charsPerSecond;
    private final boolean branching;

    private int currentIndex;
    private double revealedChars;
    private int selectedChoiceIndex;
    private boolean finished;
    private String outcome = DEFAULT_OUTCOME;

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

        boolean hasBranch = false;
        for (int i = 0; i < this.lines.size(); i++) {
            CutsceneLine line = this.lines.get(i);
            if (line.id() != null && !line.id().isBlank()) {
                labelToIndex.put(line.id(), i);
            }
            if (line.hasChoices() || line.nextLabel() != null || line.endOutcome() != null) {
                hasBranch = true;
            }
        }
        this.branching = hasBranch;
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
     * Snaps the current slide to full text if still typing; otherwise confirms the selected choice
     * (when choices are active), jumps via {@code @goto}, ends via {@code @end}, or advances sequentially.
     */
    public void advance() {
        if (finished) {
            return;
        }
        CutsceneLine line = getCurrentLine();
        int totalLength = line.text().length();
        if ((int) revealedChars < totalLength) {
            revealedChars = totalLength;
            return;
        }
        if (line.hasChoices()) {
            choose(selectedChoiceIndex);
            return;
        }
        if (line.endOutcome() != null) {
            finishWith(line.endOutcome());
            return;
        }
        if (line.nextLabel() != null) {
            jumpToLabelOrFinish(line.nextLabel());
            return;
        }
        if (currentIndex + 1 < lines.size()) {
            goToSlide(currentIndex + 1);
        } else {
            finishWith(DEFAULT_OUTCOME);
        }
    }

    /**
     * Moves the highlighted choice up or down when choices are visible on the current slide.
     *
     * @param delta {@code -1} for previous choice, {@code +1} for next choice
     */
    public void moveChoiceSelection(int delta) {
        if (!isChoicePromptVisible()) {
            return;
        }
        int count = getCurrentLine().choices().size();
        selectedChoiceIndex = (selectedChoiceIndex + delta % count + count) % count;
    }

    /**
     * Sets the highlighted choice index directly (for mouse hover).
     */
    public void setSelectedChoiceIndex(int index) {
        if (!isChoicePromptVisible()) {
            return;
        }
        int count = getCurrentLine().choices().size();
        if (index >= 0 && index < count) {
            selectedChoiceIndex = index;
        }
    }

    /**
     * Executes the choice at {@code choiceIndex} when choices are visible on the current slide.
     */
    public void choose(int choiceIndex) {
        if (!isChoicePromptVisible()) {
            return;
        }
        List<CutsceneChoice> choices = getCurrentLine().choices();
        if (choiceIndex < 0 || choiceIndex >= choices.size()) {
            return;
        }
        CutsceneChoice choice = choices.get(choiceIndex);
        if (choice.outcome() != null) {
            finishWith(choice.outcome());
        } else if (choice.targetLabel() != null) {
            jumpToLabelOrFinish(choice.targetLabel());
        } else {
            finishWith(DEFAULT_OUTCOME);
        }
    }

    /**
     * Immediately skips the remainder of the cutscene with the default outcome.
     */
    public void skip() {
        finishWith(DEFAULT_OUTCOME);
    }

    private void jumpToLabelOrFinish(String label) {
        Integer targetIndex = labelToIndex.get(label);
        if (targetIndex != null) {
            goToSlide(targetIndex);
        } else {
            finishWith(DEFAULT_OUTCOME);
        }
    }

    private void goToSlide(int index) {
        currentIndex = index;
        revealedChars = 0;
        selectedChoiceIndex = 0;
    }

    private void finishWith(String finalOutcome) {
        outcome = (finalOutcome == null || finalOutcome.isBlank()) ? DEFAULT_OUTCOME : finalOutcome;
        finished = true;
    }

    /**
     * @return {@code true} when the cutscene has completed or been skipped
     */
    public boolean isFinished() {
        return finished;
    }

    /**
     * @return completion outcome key (defaults to {@link #DEFAULT_OUTCOME})
     */
    public String getOutcome() {
        return outcome;
    }

    /**
     * @return {@code true} if the script uses labels, jumps, or choices
     */
    public boolean isBranching() {
        return branching;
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
     * @return {@code true} when choices should currently be displayed and selectable
     */
    public boolean isChoicePromptVisible() {
        return !finished && getCurrentLine().hasChoices() && isLineFullyRevealed();
    }

    /**
     * @return zero-based index of the currently highlighted choice
     */
    public int getSelectedChoiceIndex() {
        return selectedChoiceIndex;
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
