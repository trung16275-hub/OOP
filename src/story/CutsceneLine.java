package story;

/**
 * Immutable single dialogue beat for a linear visual-novel cutscene.
 *
 * @param speaker        Optional speaker nameplate label, or {@code null} for narration.
 * @param portraitPath   Optional asset path for the speaker portrait, or {@code null}.
 * @param backgroundPath Optional asset path for the full-screen background, or {@code null}.
 * @param text           Dialogue body displayed with the typewriter effect.
 */
public record CutsceneLine(
        String speaker,
        String portraitPath,
        String backgroundPath,
        String text
) {
}
