package story;

import java.util.List;

/**
 * Immutable single dialogue beat for a visual-novel cutscene, with optional jump labels,
 * completion outcomes, and branching choices.
 *
 * @param id             Optional jump label ({@code @label}) targeting this slide, or {@code null}.
 * @param speaker        Optional speaker nameplate label, or {@code null} for narration.
 * @param portraitPath   Optional asset path for the speaker portrait, or {@code null}.
 * @param backgroundPath Optional asset path for the full-screen background, or {@code null}.
 * @param text           Dialogue body displayed with the typewriter effect.
 * @param nextLabel      Optional jump target ({@code @goto}) after advancing from this slide, or {@code null}.
 * @param endOutcome     Optional completion outcome ({@code @end}) that ends the cutscene after this slide, or {@code null}.
 * @param choices        Immutable list of selectable choices shown once this slide finishes typing.
 */
public record CutsceneLine(
        String id,
        String speaker,
        String portraitPath,
        String backgroundPath,
        String text,
        String nextLabel,
        String endOutcome,
        List<CutsceneChoice> choices
) {
    public CutsceneLine {
        choices = choices == null ? List.of() : List.copyOf(choices);
    }

    /**
     * Convenience constructor for simple linear slides without labels or choices.
     */
    public CutsceneLine(String speaker, String portraitPath, String backgroundPath, String text) {
        this(null, speaker, portraitPath, backgroundPath, text, null, null, List.of());
    }

    /**
     * @return {@code true} if this slide presents selectable choices
     */
    public boolean hasChoices() {
        return !choices.isEmpty();
    }
}
