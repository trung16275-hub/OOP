package story;

/**
 * Selectable player option attached to a cutscene slide.
 *
 * @param label       Button text displayed to the player.
 * @param targetLabel Optional slide {@code @label} to jump to when selected, or {@code null}.
 * @param outcome     Optional cutscene completion outcome (for example {@code "menu"}) if this
 *                    choice terminates the cutscene immediately, or {@code null}.
 */
public record CutsceneChoice(
        String label,
        String targetLabel,
        String outcome
) {
}
