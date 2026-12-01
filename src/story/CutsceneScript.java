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
 * Loads and parses linear visual-novel cutscene scripts from classpath or {@code assets/}.
 */
public final class CutsceneScript {
    private static final String DIRECTIVE_BG = "@bg";
    private static final String DIRECTIVE_PORTRAIT = "@portrait";
    private static final String DIRECTIVE_SPEAKER = "@speaker";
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
                    flushSlide(lines, currentSpeaker, currentPortrait, currentBg, body);
                    continue;
                }
                if (trimmed.startsWith("@")) {
                    if (body.length() > 0) {
                        flushSlide(lines, currentSpeaker, currentPortrait, currentBg, body);
                    }
                    if (matchesDirective(trimmed, DIRECTIVE_BG)) {
                        currentBg = parseDirectiveValue(trimmed, DIRECTIVE_BG);
                    } else if (matchesDirective(trimmed, DIRECTIVE_PORTRAIT)) {
                        currentPortrait = parseDirectiveValue(trimmed, DIRECTIVE_PORTRAIT);
                    } else if (matchesDirective(trimmed, DIRECTIVE_SPEAKER)) {
                        currentSpeaker = parseDirectiveValue(trimmed, DIRECTIVE_SPEAKER);
                    }
                    continue;
                }
                if (body.length() > 0) {
                    body.append('\n');
                }
                body.append(rawLine);
            }
        }
        flushSlide(lines, currentSpeaker, currentPortrait, currentBg, body);
        return List.copyOf(lines);
    }

    private static void flushSlide(List<CutsceneLine> lines, String speaker, String portrait,
                                   String background, StringBuilder body) {
        if (body.length() == 0) {
            return;
        }
        lines.add(new CutsceneLine(speaker, portrait, background, body.toString()));
        body.setLength(0);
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
