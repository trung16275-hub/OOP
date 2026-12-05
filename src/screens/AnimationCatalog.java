package screens;

import util.ResourceUtil;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/** Loads sprite animations from assets/animations.properties. */
public final class AnimationCatalog {
    private static final String MANIFEST_NAME = "/animations.properties";
    private static final AnimationCatalog INSTANCE = new AnimationCatalog();

    private final Map<String, BufferedImage[]> animations = new HashMap<>();

    private AnimationCatalog() {
        Properties manifest = ResourceUtil.loadProperties(MANIFEST_NAME);
        for (String property : manifest.stringPropertyNames()) {
            if (property.startsWith("animation.")) {
                String key = property.substring("animation.".length());
                loadAnimation(key, manifest.getProperty(property).trim());
            }
        }
    }

    public static AnimationCatalog getInstance() {
        return INSTANCE;
    }

    /** Keys use the format <sprite key>.<state>, for example faceling.walk. */
    public BufferedImage[] getFrames(String key) {
        return animations.get(key);
    }

    private void loadAnimation(String key, String definition) {
        String[] parts = definition.split("\\|", 3);
        if (parts.length < 2) {
            System.err.println("Invalid animation definition for " + key + ": " + definition);
            return;
        }

        String type = parts[0].trim();
        try {
            BufferedImage[] frames = switch (type) {
                case "gif" -> AssetLoader.loadGifFrames(parts[1].trim());
                case "sequence" -> {
                    if (parts.length != 3) {
                        throw new IllegalArgumentException("sequence requires frame count and path prefix");
                    }
                    yield loadSequence(parts[2].trim(), Integer.parseInt(parts[1].trim()));
                }
                case "sheet" -> {
                    if (parts.length != 3) {
                        throw new IllegalArgumentException("sheet requires frame count and file path");
                    }
                    yield loadSpriteSheet(parts[2].trim(), Integer.parseInt(parts[1].trim()));
                }
                default -> {
                    System.err.println("Unknown animation type for " + key + ": " + type);
                    yield null;
                }
            };
            if (frames != null && frames.length > 0) {
                animations.put(key, frames);
            }
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Cannot load animation " + key + " (" + definition + "): " + e.getMessage());
        }
    }

    private BufferedImage[] loadSequence(String pathPrefix, int frameCount) {
        if (frameCount <= 0) {
            throw new IllegalArgumentException("frame count must be positive");
        }
        boolean zeroIndexed = ResourceUtil.exists(pathPrefix + "_0.png");
        BufferedImage[] frames = new BufferedImage[frameCount];
        for (int i = 0; i < frameCount; i++) {
            String path = zeroIndexed
                    ? pathPrefix + "_" + i + ".png"
                    : String.format("%s_%02d.png", pathPrefix, i + 1);
            frames[i] = AssetLoader.loadImageUncached(path);
            if (frames[i] == null) {
                return null;
            }
        }
        return frames;
    }

    private BufferedImage[] loadSpriteSheet(String path, int frameCount) {
        if (frameCount <= 0) {
            throw new IllegalArgumentException("frame count must be positive");
        }
        BufferedImage sheet = AssetLoader.loadImageUncached(path);
        if (sheet == null || sheet.getWidth() < frameCount) {
            return null;
        }
        int frameWidth = sheet.getWidth() / frameCount;
        BufferedImage[] frames = new BufferedImage[frameCount];
        for (int i = 0; i < frameCount; i++) {
            frames[i] = sheet.getSubimage(i * frameWidth, 0, frameWidth, sheet.getHeight());
        }
        return frames;
    }
}
