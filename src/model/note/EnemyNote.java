package model.note;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * Immutable lore/dossier note loaded from {@code enemy_notes.properties}.
 */
public record EnemyNote(String title, String body, String imagePath) {
    private static final String FILE_NAME = "config/enemy_notes.properties";
    private static final String TITLE_SUFFIX = ".title";
    private static final String BODY_SUFFIX = ".body";
    private static final String IMAGE_SUFFIX = ".image";

    private static final Map<String, EnemyNote> NOTES = loadCatalog();

    public boolean hasImage() {
        return imagePath != null && !imagePath.isEmpty();
    }

    public static EnemyNote find(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        return NOTES.get(id);
    }

    public static boolean exists(String id) {
        return find(id) != null;
    }

    private static Map<String, EnemyNote> loadCatalog() {
        Properties properties = loadProperties();
        Set<String> ids = new HashSet<>();
        for (String key : properties.stringPropertyNames()) {
            if (key.endsWith(TITLE_SUFFIX)) {
                ids.add(key.substring(0, key.length() - TITLE_SUFFIX.length()));
            }
        }

        Map<String, EnemyNote> catalog = new HashMap<>(ids.size());
        for (String id : ids) {
            String title = properties.getProperty(id + TITLE_SUFFIX);
            String body = properties.getProperty(id + BODY_SUFFIX);
            if (title == null || body == null) {
                continue;
            }
            String imagePath = properties.getProperty(id + IMAGE_SUFFIX, "").trim();
            catalog.put(id, new EnemyNote(title, body, imagePath.isEmpty() ? null : imagePath));
        }
        return Map.copyOf(catalog);
    }

    private static Properties loadProperties() {
        Properties notes = new Properties();
        InputStream resource = EnemyNote.class.getResourceAsStream("/" + FILE_NAME);
        try (InputStream input = resource != null
                ? resource
                : Files.newInputStream(Path.of("assets", FILE_NAME))) {
            notes.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("Cannot read " + FILE_NAME + " - " + e.getMessage());
        }
        return notes;
    }
}
