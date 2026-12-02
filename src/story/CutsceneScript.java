package story;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads and parses visual-novel cutscene scripts from classpath or {@code assets/}.
 *
 * <p>Supported directives:
 * <ul>
 *   <li>{@code @bg <path | none>} — persistent background CG</li>
 *   <li>{@code @portrait <path | none>} — persistent speaker portrait</li>
 *   <li>{@code @speaker <name | none>} — persistent speaker nameplate</li>
 *   <li>{@code @label <id>} — assigns a jump target to the next slide</li>
 *   <li>{@code @choice <Label Text> -> <targetLabel | @end:<outcome>>} — attaches a choice to the slide</li>
 *   <li>{@code @goto <targetLabel>} — jumps to {@code targetLabel} after advancing from this slide</li>
 *   <li>{@code @end <outcome>} — finishes the cutscene with {@code outcome} after advancing from this slide</li>
 * </ul>
 */
public final class CutsceneScript {
    private static final String DIRECTIVE_BG = "@bg";
    private static final String DIRECTIVE_PORTRAIT = "@portrait";
    private static final String DIRECTIVE_SPEAKER = "@speaker";
    private static final String DIRECTIVE_LABEL = "@label";
    private static final String DIRECTIVE_CHOICE = "@choice";
    private static final String DIRECTIVE_GOTO = "@goto";
    private static final String DIRECTIVE_END = "@end";
    private static final String END_TARGET_PREFIX = "@end:";
    private static final String SLIDE_SEPARATOR = "---";

    private CutsceneScript() {
    }

    /**
     * Loads a cutscene script from a resource path such as {@code /story/prologue.txt}.
     * Falls back to {@code assets/<path>} on the filesystem if not found on the classpath.
     *
     * @param scriptPath classpath or assets-relative script path
     * @return immutable list of parsed cutscene slides (empty if missing or unreadable)
     */
    public static List<CutsceneLine> load(String scriptPath) {
        if (scriptPath == null || scriptPath.isBlank()) {
            return List.of();
        }
        String cleanPath = scriptPath.startsWith("/") ? scriptPath : "/" + scriptPath;
        InputStream resource = CutsceneScript.class.getResourceAsStream(cleanPath);
        try (InputStream input = resource != null ? resource
                : Files.newInputStream(Path.of("assets", cleanPath.substring(1)));
             Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return parse(reader);
        } catch (IOException e) {
            System.err.println("Cannot read cutscene script " + scriptPath + " - " + e.getMessage());
            return List.of();
        }
    }

    /**
     * Parses a cutscene script from an open character stream.
     *
     * @param reader UTF-8 character reader for the script content
     * @return immutable list of parsed {@link CutsceneLine} entries
     * @throws IOException if reading fails
     */
    public static List<CutsceneLine> parse(Reader reader) throws IOException {
        List<CutsceneLine> lines = new ArrayList<>();
        String currentBg = null;
        String currentPortrait = null;
        String currentSpeaker = null;

        String pendingLabel = null;
        String pendingGoto = null;
        String pendingEnd = null;
        List<CutsceneChoice> pendingChoices = new ArrayList<>();
        StringBuilder body = new StringBuilder();

        try (BufferedReader buffered = new BufferedReader(reader)) {
            String rawLine;
            boolean firstLine = true;
            while ((rawLine = buffered.readLine()) != null) {
                if (firstLine) {
                    rawLine = stripBom(rawLine);
                    firstLine = false;
                }
                String trimmed = rawLine.trim();
                if (trimmed.startsWith("#")) {
                    continue;
                }
                if (trimmed.isEmpty() || SLIDE_SEPARATOR.equals(trimmed)) {
                    if (body.length() > 0) {
                        lines.add(new CutsceneLine(
                                pendingLabel, currentSpeaker, currentPortrait, currentBg,
                                body.toString(), pendingGoto, pendingEnd, pendingChoices
                        ));
                        body.setLength(0);
                        pendingLabel = null;
                        pendingGoto = null;
                        pendingEnd = null;
                        pendingChoices.clear();
                    }
                    continue;
                }
                if (trimmed.startsWith("@")) {
                    if (matchesDirective(trimmed, DIRECTIVE_CHOICE)) {
                        CutsceneChoice choice = parseChoice(trimmed);
                        if (choice != null) {
                            pendingChoices.add(choice);
                        }
                        continue;
                    }
                    if (matchesDirective(trimmed, DIRECTIVE_GOTO)) {
                        pendingGoto = parseDirectiveValue(trimmed, DIRECTIVE_GOTO);
                        continue;
                    }
                    if (matchesDirective(trimmed, DIRECTIVE_END)) {
                        String outcome = parseDirectiveValue(trimmed, DIRECTIVE_END);
                        pendingEnd = outcome == null ? CutscenePlayer.DEFAULT_OUTCOME : outcome;
                        continue;
                    }

                    // Persistent / slide-header directives flush any accumulated slide first.
                    if (body.length() > 0) {
                        lines.add(new CutsceneLine(
                                pendingLabel, currentSpeaker, currentPortrait, currentBg,
                                body.toString(), pendingGoto, pendingEnd, pendingChoices
                        ));
                        body.setLength(0);
                        pendingLabel = null;
                        pendingGoto = null;
                        pendingEnd = null;
                        pendingChoices.clear();
                    }
                    if (matchesDirective(trimmed, DIRECTIVE_BG)) {
                        currentBg = parseDirectiveValue(trimmed, DIRECTIVE_BG);
                    } else if (matchesDirective(trimmed, DIRECTIVE_PORTRAIT)) {
                        currentPortrait = parseDirectiveValue(trimmed, DIRECTIVE_PORTRAIT);
                    } else if (matchesDirective(trimmed, DIRECTIVE_SPEAKER)) {
                        currentSpeaker = parseDirectiveValue(trimmed, DIRECTIVE_SPEAKER);
                    } else if (matchesDirective(trimmed, DIRECTIVE_LABEL)) {
                        pendingLabel = parseDirectiveValue(trimmed, DIRECTIVE_LABEL);
                    }
                    continue;
                }
                if (body.length() > 0) {
                    body.append('\n');
                }
                body.append(rawLine);
            }
        }
        if (body.length() > 0) {
            lines.add(new CutsceneLine(
                    pendingLabel, currentSpeaker, currentPortrait, currentBg,
                    body.toString(), pendingGoto, pendingEnd, pendingChoices
            ));
        }
        return List.copyOf(lines);
    }

    private static CutsceneChoice parseChoice(String trimmed) {
        String payload = trimmed.substring(DIRECTIVE_CHOICE.length()).trim();
        int arrow = payload.lastIndexOf("->");
        if (arrow <= 0) {
            return null;
        }
        String label = payload.substring(0, arrow).trim();
        String target = payload.substring(arrow + 2).trim();
        if (label.isEmpty() || target.isEmpty()) {
            return null;
        }
        if (target.startsWith(END_TARGET_PREFIX)) {
            String outcome = target.substring(END_TARGET_PREFIX.length()).trim();
            return new CutsceneChoice(label, null, outcome.isEmpty() ? CutscenePlayer.DEFAULT_OUTCOME : outcome);
        }
        if ("@end".equalsIgnoreCase(target)) {
            return new CutsceneChoice(label, null, CutscenePlayer.DEFAULT_OUTCOME);
        }
        return new CutsceneChoice(label, target, null);
    }

    private static boolean matchesDirective(String trimmed, String directive) {
        return trimmed.equals(directive)
                || (trimmed.startsWith(directive) && Character.isWhitespace(trimmed.charAt(directive.length())));
    }

    private static String parseDirectiveValue(String trimmed, String directive) {
        String value = trimmed.substring(directive.length()).trim();
        if (value.isEmpty() || "none".equalsIgnoreCase(value)) {
            return null;
        }
        return value;
    }

    private static String stripBom(String line) {
        return !line.isEmpty() && line.charAt(0) == '\uFEFF' ? line.substring(1) : line;
    }
}
