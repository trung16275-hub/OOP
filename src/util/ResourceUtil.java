package util;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * Shared resource lookup utility resolving classpath assets first and falling back
 * to the local {@code assets/} directory when running unpacked from an IDE.
 */
public final class ResourceUtil {
    private static final String ASSETS_DIR = "assets";

    private ResourceUtil() {
    }

    /** Normalizes an asset path to start with a single leading slash. */
    public static String normalizePath(String path) {
        if (path == null) {
            return null;
        }
        return path.startsWith("/") ? path : "/" + path;
    }

    /** Returns true if the resource exists on the classpath or under {@code assets/}. */
    public static boolean exists(String path) {
        String cleanPath = normalizePath(path);
        if (cleanPath == null || cleanPath.isBlank()) {
            return false;
        }
        if (ResourceUtil.class.getResource(cleanPath) != null) {
            return true;
        }
        return new File(ASSETS_DIR, cleanPath.substring(1)).isFile();
    }

    /** Opens an {@link InputStream} for the given resource path, or returns null if missing. */
    public static InputStream openStream(String path) {
        String cleanPath = normalizePath(path);
        if (cleanPath == null || cleanPath.isBlank()) {
            return null;
        }
        InputStream classpathStream = ResourceUtil.class.getResourceAsStream(cleanPath);
        if (classpathStream != null) {
            return classpathStream;
        }
        File file = new File(ASSETS_DIR, cleanPath.substring(1));
        if (file.isFile()) {
            try {
                return new FileInputStream(file);
            } catch (IOException e) {
                System.err.println("Error opening asset file " + file.getPath() + ": " + e.getMessage());
            }
        }
        return null;
    }

    /** Loads a UTF-8 {@link Properties} manifest from classpath or {@code assets/}. */
    public static Properties loadProperties(String path) {
        Properties props = new Properties();
        try (InputStream stream = openStream(path)) {
            if (stream == null) {
                System.err.println("Properties asset not found: " + path);
                return props;
            }
            props.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("Failed reading properties asset " + path + ": " + e.getMessage());
        }
        return props;
    }
}
