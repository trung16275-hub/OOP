package audio;

import util.ResourceUtil;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.BooleanControl;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;

/**
 * Pure Java {@code javax.sound.sampled} audio engine with:
 * <ul>
 *   <li>In-memory decoded PCM caching (classpath + {@code assets/} fallback)</li>
 *   <li>Automatic 24-bit / non-standard PCM conversion to 16-bit PCM for mixer compatibility</li>
 *   <li>Per-sound voice pooling and cooldown rate-limiting</li>
 *   <li>Dual looping ambient channels (floor bed + Boss Room tension overlay) and SFX loops</li>
 *   <li>Real-time Master / Ambient / SFX volume &amp; Mute gain updates</li>
 *   <li>Headless-safe degradation when no audio hardware mixer is available</li>
 * </ul>
 */
public final class AudioManager implements SoundEngine {

    /** Decoded 16-bit PCM audio buffer ready to open into one or more {@link Clip} instances. */
    public record DecodedAudio(AudioFormat format, byte[] pcmData) {
    }

    private static final int MAX_OPEN_SFX_CLIPS = 24;

    private static final class VoicePool {
        final List<Clip> clips = new ArrayList<>();
        int nextIndex;
        boolean hasPlayed;
        long lastPlayNanos;
    }

    private final AudioConfig config;
    private final Map<String, Optional<DecodedAudio>> audioCache = new ConcurrentHashMap<>();
    private final Map<SoundId, VoicePool> sfxPools = new EnumMap<>(SoundId.class);
    private final Map<SoundId, Clip> activeSfxLoops = new EnumMap<>(SoundId.class);
    private final Map<Clip, Float> clipGainScales = new IdentityHashMap<>();
    private final AtomicBoolean preloadStarted = new AtomicBoolean();

    private SoundId currentAmbientId;
    private Clip currentAmbientClip;
    private SoundId currentOverlayId;
    private Clip currentOverlayClip;

    private volatile float masterVolume;
    private volatile float ambientVolume;
    private volatile float sfxVolume;
    private volatile boolean muted;
    private volatile boolean audioAvailable = true;
    private volatile boolean closed;

    public AudioManager() {
        this(AudioConfig.loadDefault());
    }

    public AudioManager(AudioConfig config) {
        this.config = config != null ? config : AudioConfig.loadDefault();
        this.masterVolume = this.config.getDefaultMasterVolume();
        this.ambientVolume = this.config.getDefaultAmbientVolume();
        this.sfxVolume = this.config.getDefaultSfxVolume();
    }

    /** Computes linear effective gain in [0.0, 1.0] for a sound entry and optional scale. */
    public float computeEffectiveGain(AudioConfig.SoundEntry entry, float gainScale) {
        if (entry == null || muted) {
            return 0f;
        }
        float bus = switch (entry.category()) {
            case AMBIENT -> ambientVolume;
            case SFX, UI -> sfxVolume;
        };
        float scale = Float.isFinite(gainScale) ? Math.max(0f, gainScale) : 1f;
        return AudioConfig.clamp01(entry.baseGain() * scale * bus * masterVolume);
    }

    /** Converts a linear gain in [0.0, 1.0] to decibels, clamped to [minDb, maxDb]. */
    public static float linearToDecibels(float linearGain, float minDb, float maxDb) {
        if (!Float.isFinite(linearGain) || linearGain <= 0.0001f) {
            return minDb;
        }
        float db = (float) (20.0 * Math.log10(Math.min(1.0f, linearGain)));
        return Math.max(minDb, Math.min(maxDb, db));
    }

    @Override
    public void play(SoundId id) {
        play(id, 1.0f);
    }

    @Override
    public void play(SoundId id, float gainScale) {
        if (closed || !audioAvailable || id == null) {
            return;
        }
        AudioConfig.SoundEntry entry = config.getEntry(id);
        if (entry == null) {
            return;
        }
        // Decode WAV outside the playback lock so UI/game threads are never blocked on I/O.
        DecodedAudio decoded = loadDecodedAudio(entry.resourcePath());
        if (decoded == null || decoded.pcmData().length == 0) {
            return;
        }

        synchronized (this) {
            if (closed || !audioAvailable) {
                return;
            }
            VoicePool pool = sfxPools.computeIfAbsent(id, k -> new VoicePool());
            long now = System.nanoTime();
            if (entry.cooldownMs() > 0 && pool.hasPlayed
                    && (now - pool.lastPlayNanos) < entry.cooldownMs() * 1_000_000L) {
                return;
            }

            Clip clip = acquireClip(entry, pool, decoded);
            if (clip == null) {
                return;
            }

            pool.hasPlayed = true;
            pool.lastPlayNanos = now;
            float safeScale = Float.isFinite(gainScale) ? Math.max(0f, gainScale) : 1f;
            clipGainScales.put(clip, safeScale);
            applyGain(clip, computeEffectiveGain(entry, safeScale));
            clip.stop();
            clip.setFramePosition(0);
            clip.start();
        }
    }

    @Override
    public void playLoop(SoundId id) {
        if (closed || !audioAvailable || id == null) {
            return;
        }
        AudioConfig.SoundEntry entry = config.getEntry(id);
        if (entry == null) {
            return;
        }
        DecodedAudio decoded = loadDecodedAudio(entry.resourcePath());
        synchronized (this) {
            if (closed || !audioAvailable) {
                return;
            }
            Clip existing = activeSfxLoops.get(id);
            if (existing != null) {
                if (!existing.isRunning()) {
                    applyGain(existing, computeEffectiveGain(entry, 1.0f));
                    existing.loop(Clip.LOOP_CONTINUOUSLY);
                }
                return;
            }
            if (decoded == null || decoded.pcmData().length == 0) {
                return;
            }
            Clip clip = openClip(decoded);
            if (clip == null) {
                return;
            }
            applyGain(clip, computeEffectiveGain(entry, 1.0f));
            clip.setFramePosition(0);
            clip.loop(Clip.LOOP_CONTINUOUSLY);
            activeSfxLoops.put(id, clip);
        }
    }

    @Override
    public synchronized void stopLoop(SoundId id) {
        if (id == null) {
            return;
        }
        Clip clip = activeSfxLoops.get(id);
        if (clip != null && clip.isRunning()) {
            clip.stop();
            clip.setFramePosition(0);
        }
    }

    @Override
    public synchronized void stopAllSfxLoops() {
        for (Clip clip : activeSfxLoops.values()) {
            if (clip != null && clip.isRunning()) {
                clip.stop();
                clip.setFramePosition(0);
            }
        }
    }

    @Override
    public void setAmbient(SoundId id) {
        if (closed) {
            return;
        }
        AudioConfig.SoundEntry entry = (audioAvailable && id != null) ? config.getEntry(id) : null;
        DecodedAudio decoded = entry != null ? loadDecodedAudio(entry.resourcePath()) : null;

        synchronized (this) {
            if (closed) {
                return;
            }
            if (id == currentAmbientId && currentAmbientClip != null && currentAmbientClip.isRunning()) {
                return;
            }
            stopAndCloseClip(currentAmbientClip);
            currentAmbientClip = null;
            currentAmbientId = id;

            if (!audioAvailable || entry == null || decoded == null || decoded.pcmData().length == 0) {
                return;
            }
            Clip clip = openClip(decoded);
            if (clip == null) {
                return;
            }
            applyGain(clip, computeEffectiveGain(entry, 1.0f));
            clip.setFramePosition(0);
            clip.loop(Clip.LOOP_CONTINUOUSLY);
            currentAmbientClip = clip;
        }
    }

    @Override
    public void setOverlayAmbient(SoundId id) {
        if (closed) {
            return;
        }
        AudioConfig.SoundEntry entry = (audioAvailable && id != null) ? config.getEntry(id) : null;
        DecodedAudio decoded = entry != null ? loadDecodedAudio(entry.resourcePath()) : null;

        synchronized (this) {
            if (closed) {
                return;
            }
            if (id == currentOverlayId && currentOverlayClip != null && currentOverlayClip.isRunning()) {
                return;
            }
            stopAndCloseClip(currentOverlayClip);
            currentOverlayClip = null;
            currentOverlayId = id;

            if (!audioAvailable || entry == null || decoded == null || decoded.pcmData().length == 0) {
                return;
            }
            Clip clip = openClip(decoded);
            if (clip == null) {
                return;
            }
            applyGain(clip, computeEffectiveGain(entry, 1.0f));
            clip.setFramePosition(0);
            clip.loop(Clip.LOOP_CONTINUOUSLY);
            currentOverlayClip = clip;
        }
    }

    @Override
    public float getMasterVolume() {
        return masterVolume;
    }

    @Override
    public synchronized void setMasterVolume(float volume) {
        this.masterVolume = AudioConfig.clamp01(volume);
        refreshActiveGains();
    }

    @Override
    public float getAmbientVolume() {
        return ambientVolume;
    }

    @Override
    public synchronized void setAmbientVolume(float volume) {
        this.ambientVolume = AudioConfig.clamp01(volume);
        refreshActiveGains();
    }

    @Override
    public float getSfxVolume() {
        return sfxVolume;
    }

    @Override
    public synchronized void setSfxVolume(float volume) {
        this.sfxVolume = AudioConfig.clamp01(volume);
        refreshActiveGains();
    }

    @Override
    public boolean isMuted() {
        return muted;
    }

    @Override
    public synchronized void setMuted(boolean muted) {
        this.muted = muted;
        refreshActiveGains();
    }

    @Override
    public synchronized boolean toggleMute() {
        boolean next = !muted;
        setMuted(next);
        return next;
    }

    @Override
    public void preloadAsync() {
        if (!preloadStarted.compareAndSet(false, true)) {
            return;
        }
        Thread loader = new Thread(() -> {
            for (AudioConfig.SoundEntry entry : config.getEntries().values()) {
                if (closed) {
                    return;
                }
                loadDecodedAudio(entry.resourcePath());
            }
        }, "audio-preloader");
        loader.setDaemon(true);
        loader.start();
    }

    @Override
    public synchronized void close() {
        closed = true;
        stopAndCloseClip(currentAmbientClip);
        currentAmbientClip = null;
        currentAmbientId = null;

        stopAndCloseClip(currentOverlayClip);
        currentOverlayClip = null;
        currentOverlayId = null;

        for (Clip clip : activeSfxLoops.values()) {
            stopAndCloseClip(clip);
        }
        activeSfxLoops.clear();

        for (VoicePool pool : sfxPools.values()) {
            for (Clip clip : pool.clips) {
                stopAndCloseClip(clip);
            }
            pool.clips.clear();
        }
        sfxPools.clear();
        clipGainScales.clear();
    }

    /** Decodes a WAV resource into standard 16-bit signed little-endian PCM (cached, including misses). */
    public DecodedAudio loadDecodedAudio(String resourcePath) {
        if (resourcePath == null || resourcePath.isBlank()) {
            return null;
        }
        return audioCache.computeIfAbsent(resourcePath, p -> Optional.ofNullable(decodeWavResource(p))).orElse(null);
    }

    /** Static helper for tests and loader to decode a WAV from classpath or {@code assets/}. */
    public static DecodedAudio decodeWavResource(String resourcePath) {
        InputStream raw = ResourceUtil.openStream(resourcePath);
        if (raw == null) {
            System.err.println("Audio asset not found: " + resourcePath);
            return null;
        }

        try (BufferedInputStream bis = new BufferedInputStream(raw);
             AudioInputStream source = AudioSystem.getAudioInputStream(bis)) {
            AudioFormat srcFmt = source.getFormat();
            AudioFormat pcm16 = new AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED,
                    srcFmt.getSampleRate(),
                    16,
                    srcFmt.getChannels(),
                    srcFmt.getChannels() * 2,
                    srcFmt.getSampleRate(),
                    false
            );

            if (srcFmt.matches(pcm16)) {
                return new DecodedAudio(pcm16, readAllBytes(source));
            }

            if (AudioSystem.isConversionSupported(pcm16, srcFmt)) {
                try (AudioInputStream converted = AudioSystem.getAudioInputStream(pcm16, source)) {
                    return new DecodedAudio(pcm16, readAllBytes(converted));
                }
            }

            // Fallback manual down-conversion for 24-bit signed little-endian PCM
            if (srcFmt.getEncoding() == AudioFormat.Encoding.PCM_SIGNED
                    && srcFmt.getSampleSizeInBits() == 24
                    && !srcFmt.isBigEndian()) {
                byte[] raw24 = readAllBytes(source);
                byte[] out16 = downconvert24LeTo16Le(raw24);
                return new DecodedAudio(pcm16, out16);
            }

            return new DecodedAudio(srcFmt, readAllBytes(source));
        } catch (UnsupportedAudioFileException | IOException e) {
            System.err.println("Failed decoding audio asset " + resourcePath + ": " + e.getMessage());
            return null;
        }
    }

    private static byte[] downconvert24LeTo16Le(byte[] raw24) {
        int samples = raw24.length / 3;
        byte[] out16 = new byte[samples * 2];
        for (int i = 0; i < samples; i++) {
            out16[i * 2] = raw24[i * 3 + 1];
            out16[i * 2 + 1] = raw24[i * 3 + 2];
        }
        return out16;
    }

    private static byte[] readAllBytes(AudioInputStream ais) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int read;
        while ((read = ais.read(buf)) != -1) {
            baos.write(buf, 0, read);
        }
        return baos.toByteArray();
    }

    private Clip acquireClip(AudioConfig.SoundEntry entry, VoicePool pool, DecodedAudio decoded) {
        for (Clip clip : pool.clips) {
            if (!clip.isRunning()) {
                return clip;
            }
        }
        if (pool.clips.size() < entry.maxVoices()) {
            if (countOpenPooledClips() >= MAX_OPEN_SFX_CLIPS) {
                evictIdlePoolClip(pool);
            }
            Clip created = openClip(decoded);
            if (created == null && evictIdlePoolClip(pool)) {
                created = openClip(decoded);
            }
            if (created != null) {
                pool.clips.add(created);
                return created;
            }
            return null;
        }
        if (pool.clips.isEmpty()) {
            return null;
        }
        Clip stolen = pool.clips.get(pool.nextIndex % pool.clips.size());
        pool.nextIndex = (pool.nextIndex + 1) % pool.clips.size();
        return stolen;
    }

    private int countOpenPooledClips() {
        int total = 0;
        for (VoicePool p : sfxPools.values()) {
            total += p.clips.size();
        }
        return total;
    }

    private boolean evictIdlePoolClip(VoicePool exclude) {
        VoicePool oldestPool = null;
        Clip oldestClip = null;
        long oldestPlayNanos = Long.MAX_VALUE;
        for (VoicePool p : sfxPools.values()) {
            if (p == exclude || p.clips.isEmpty()) {
                continue;
            }
            for (Clip candidate : p.clips) {
                if (!candidate.isRunning()) {
                    long ageKey = p.hasPlayed ? p.lastPlayNanos : Long.MIN_VALUE;
                    if (oldestPool == null || ageKey - oldestPlayNanos < 0L) {
                        oldestPool = p;
                        oldestClip = candidate;
                        oldestPlayNanos = ageKey;
                    }
                    break;
                }
            }
        }
        if (oldestPool != null && oldestClip != null) {
            oldestPool.clips.remove(oldestClip);
            clipGainScales.remove(oldestClip);
            stopAndCloseClip(oldestClip);
            return true;
        }
        return false;
    }

    private Clip openClip(DecodedAudio decoded) {
        if (decoded == null || decoded.pcmData().length == 0) {
            return null;
        }
        try {
            DataLine.Info info = new DataLine.Info(Clip.class, decoded.format());
            Clip clip = (Clip) AudioSystem.getLine(info);
            clip.open(decoded.format(), decoded.pcmData(), 0, decoded.pcmData().length);
            return clip;
        } catch (LineUnavailableException e) {
            System.err.println("Audio mixer line busy (" + e.getMessage() + "); skipping clip.");
            return null;
        } catch (IllegalArgumentException | SecurityException e) {
            audioAvailable = false;
            System.err.println("Audio output unavailable (" + e.getMessage() + "); running silently.");
            return null;
        }
    }

    private void refreshActiveGains() {
        if (currentAmbientClip != null && currentAmbientId != null) {
            applyGain(currentAmbientClip, computeEffectiveGain(config.getEntry(currentAmbientId), 1.0f));
        }
        if (currentOverlayClip != null && currentOverlayId != null) {
            applyGain(currentOverlayClip, computeEffectiveGain(config.getEntry(currentOverlayId), 1.0f));
        }
        for (Map.Entry<SoundId, Clip> e : activeSfxLoops.entrySet()) {
            Clip clip = e.getValue();
            if (clip != null) {
                applyGain(clip, computeEffectiveGain(config.getEntry(e.getKey()), 1.0f));
            }
        }
        for (Map.Entry<SoundId, VoicePool> e : sfxPools.entrySet()) {
            AudioConfig.SoundEntry entry = config.getEntry(e.getKey());
            for (Clip clip : e.getValue().clips) {
                if (clip != null && clip.isRunning()) {
                    float scale = clipGainScales.getOrDefault(clip, 1.0f);
                    applyGain(clip, computeEffectiveGain(entry, scale));
                }
            }
        }
    }

    private static void applyGain(Clip clip, float linearGain) {
        if (clip == null || !clip.isOpen()) {
            return;
        }
        boolean silence = !Float.isFinite(linearGain) || linearGain <= 0.0001f;
        if (clip.isControlSupported(BooleanControl.Type.MUTE)) {
            BooleanControl muteCtrl = (BooleanControl) clip.getControl(BooleanControl.Type.MUTE);
            muteCtrl.setValue(silence);
        }
        if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
            FloatControl gainCtrl = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
            float db = linearToDecibels(linearGain, gainCtrl.getMinimum(), gainCtrl.getMaximum());
            gainCtrl.setValue(db);
        }
    }

    private static void stopAndCloseClip(Clip clip) {
        if (clip == null) {
            return;
        }
        try {
            if (clip.isRunning()) {
                clip.stop();
            }
            if (clip.isOpen()) {
                clip.close();
            }
        } catch (RuntimeException ignored) {
            // Safe cleanup on shutdown
        }
    }
}
