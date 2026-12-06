package audio;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

/**
 * Loads data-driven audio definitions (paths, categories, gains, cooldowns, voice limits)
 * from {@code /config/audio.properties} on the classpath or {@code assets/config/audio.properties}.
 */
public final class AudioConfig {
    public static final String DEFAULT_CONFIG_PATH = "/config/audio.properties";

    /** Immutable configuration entry for a single {@link SoundId}. */
    public record SoundEntry(
            SoundId id,
            String resourcePath,
            AudioCategory category,
            float baseGain,
            long cooldownMs,
            int maxVoices
    ) {
        public SoundEntry {
            if (id == null || resourcePath == null || resourcePath.isBlank() || category == null) {
                throw new IllegalArgumentException("SoundEntry requires non-null id, resourcePath, and category.");
            }
            baseGain = clamp01(baseGain);
            cooldownMs = Math.max(0L, cooldownMs);
            maxVoices = Math.max(1, maxVoices);
        }
    }

    private final float defaultMasterVolume;
    private final float defaultAmbientVolume;
    private final float defaultSfxVolume;
    private final Map<SoundId, SoundEntry> entries;

    public AudioConfig(float defaultMasterVolume, float defaultAmbientVolume, float defaultSfxVolume,
                       Map<SoundId, SoundEntry> entries) {
        this.defaultMasterVolume = clamp01(defaultMasterVolume);
        this.defaultAmbientVolume = clamp01(defaultAmbientVolume);
        this.defaultSfxVolume = clamp01(defaultSfxVolume);
        EnumMap<SoundId, SoundEntry> copy = new EnumMap<>(SoundId.class);
        if (entries != null) {
            copy.putAll(entries);
        }
        this.entries = Collections.unmodifiableMap(copy);
    }

    /** Loads the default audio configuration from classpath or filesystem fallback. */
    public static AudioConfig loadDefault() {
        return load(DEFAULT_CONFIG_PATH);
    }

    /** Loads audio configuration from the given classpath resource or {@code assets/} fallback. */
    public static AudioConfig load(String resourcePath) {
        Properties props = new Properties();
        String cleanPath = resourcePath.startsWith("/") ? resourcePath : "/" + resourcePath;
        boolean loaded = false;

        try (InputStream is = AudioConfig.class.getResourceAsStream(cleanPath)) {
            if (is != null) {
                props.load(is);
                loaded = true;
            }
        } catch (IOException e) {
            System.err.println("Error reading classpath audio config: " + cleanPath);
        }

        if (!loaded) {
            File fallback = new File("assets", cleanPath.substring(1));
            if (fallback.exists()) {
                try (InputStream is = new FileInputStream(fallback)) {
                    props.load(is);
                    loaded = true;
                } catch (IOException e) {
                    System.err.println("Error reading file audio config: " + fallback.getPath());
                }
            }
        }

        if (!loaded) {
            System.err.println("Audio config not found: " + resourcePath);
        }

        return parse(props);
    }

    /** Parses loaded properties into a validated {@link AudioConfig}. */
    public static AudioConfig parse(Properties props) {
        float master = parseFloat(props.getProperty("DEFAULT_MASTER_VOLUME"), 0.85f);
        float ambient = parseFloat(props.getProperty("DEFAULT_AMBIENT_VOLUME"), 0.65f);
        float sfx = parseFloat(props.getProperty("DEFAULT_SFX_VOLUME"), 0.85f);

        EnumMap<SoundId, SoundEntry> map = new EnumMap<>(SoundId.class);
        for (SoundId id : SoundId.values()) {
            String raw = props.getProperty(id.name());
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String[] parts = raw.split(",");
            if (parts.length < 5) {
                System.err.println("Invalid audio config line for " + id + ": " + raw);
                continue;
            }
            try {
                String path = parts[0].trim();
                AudioCategory category = AudioCategory.valueOf(parts[1].trim().toUpperCase());
                float gain = parseFloat(parts[2].trim(), 0.75f);
                long cooldownMs = Long.parseLong(parts[3].trim());
                int maxVoices = Integer.parseInt(parts[4].trim());
                map.put(id, new SoundEntry(id, path, category, gain, cooldownMs, maxVoices));
            } catch (RuntimeException e) {
                System.err.println("Failed parsing audio entry for " + id + ": " + e.getMessage());
            }
        }
        return new AudioConfig(master, ambient, sfx, map);
    }

    public float getDefaultMasterVolume() {
        return defaultMasterVolume;
    }

    public float getDefaultAmbientVolume() {
        return defaultAmbientVolume;
    }

    public float getDefaultSfxVolume() {
        return defaultSfxVolume;
    }

    public SoundEntry getEntry(SoundId id) {
        return id == null ? null : entries.get(id);
    }

    public Map<SoundId, SoundEntry> getEntries() {
        return entries;
    }

    private static float parseFloat(String raw, float fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            float v = Float.parseFloat(raw.trim());
            return Float.isFinite(v) ? clamp01(v) : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    public static float clamp01(float value) {
        if (!Float.isFinite(value)) {
            return 0f;
        }
        return Math.max(0f, Math.min(1f, value));
    }
}
