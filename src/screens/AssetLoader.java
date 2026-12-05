package screens;

import util.ResourceUtil;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Centralized cached loader for static images, properly composited animated GIF frames,
 * and premultiplied ARGB conversion.
 */
public final class AssetLoader {
    private static final Map<String, Optional<BufferedImage>> IMAGE_CACHE = new ConcurrentHashMap<>();

    private AssetLoader() {
    }

    /** Loads and caches a static image (including caching negative misses). */
    public static BufferedImage loadImage(String path) {
        String cleanPath = ResourceUtil.normalizePath(path);
        if (cleanPath == null || cleanPath.isBlank()) {
            return null;
        }
        return IMAGE_CACHE.computeIfAbsent(cleanPath, p -> Optional.ofNullable(readUncachedImage(p))).orElse(null);
    }

    /** Loads a static image without retaining a strong reference in the global cache. */
    public static BufferedImage loadImageUncached(String path) {
        String cleanPath = ResourceUtil.normalizePath(path);
        return (cleanPath == null || cleanPath.isBlank()) ? null : readUncachedImage(cleanPath);
    }

    /** Converts a BufferedImage to {@code TYPE_INT_ARGB_PRE} for faster Swing blitting. */
    public static BufferedImage toPremultiplied(BufferedImage src) {
        if (src == null || src.getType() == BufferedImage.TYPE_INT_ARGB_PRE) {
            return src;
        }
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    /**
     * Decodes all frames of an animated GIF, properly applying frame offsets and disposal methods
     * onto a full canvas so delta-optimized GIFs never tear or smear.
     */
    public static BufferedImage[] loadGifFrames(String path) throws IOException {
        try (InputStream stream = ResourceUtil.openStream(path)) {
            if (stream == null) {
                throw new IOException("Asset not found: " + path);
            }
            try (ImageInputStream imageStream = ImageIO.createImageInputStream(stream)) {
                if (imageStream == null) {
                    throw new IOException("Unsupported image stream: " + path);
                }
                Iterator<ImageReader> readers = ImageIO.getImageReaders(imageStream);
                if (!readers.hasNext()) {
                    throw new IOException("No image reader found: " + path);
                }

                ImageReader reader = readers.next();
                try {
                    reader.setInput(imageStream, false, false);
                    int count = reader.getNumImages(true);
                    if (count <= 0) {
                        return new BufferedImage[0];
                    }

                    int[] canvasSize = readLogicalScreenSize(reader);
                    BufferedImage first = reader.read(0);
                    int canvasW = Math.max(canvasSize[0], first.getWidth());
                    int canvasH = Math.max(canvasSize[1], first.getHeight());

                    BufferedImage canvas = new BufferedImage(canvasW, canvasH, BufferedImage.TYPE_INT_ARGB);
                    BufferedImage previous = null;
                    List<BufferedImage> frames = new ArrayList<>(count);

                    for (int i = 0; i < count; i++) {
                        BufferedImage raw = (i == 0) ? first : reader.read(i);
                        GifFrameMeta meta = readFrameMeta(reader.getImageMetadata(i), raw.getWidth(), raw.getHeight());

                        if ("restoreToPrevious".equals(meta.disposal())) {
                            previous = copyImage(canvas);
                        }

                        Graphics2D g = canvas.createGraphics();
                        try {
                            g.drawImage(raw, meta.left(), meta.top(), null);
                        } finally {
                            g.dispose();
                        }

                        frames.add(copyImage(canvas));

                        if ("restoreToBackgroundColor".equals(meta.disposal())) {
                            Graphics2D clearG = canvas.createGraphics();
                            try {
                                clearG.setComposite(AlphaComposite.Clear);
                                clearG.fillRect(meta.left(), meta.top(), meta.width(), meta.height());
                            } finally {
                                clearG.dispose();
                            }
                        } else if ("restoreToPrevious".equals(meta.disposal()) && previous != null) {
                            Graphics2D restoreG = canvas.createGraphics();
                            try {
                                restoreG.setComposite(AlphaComposite.Src);
                                restoreG.drawImage(previous, 0, 0, null);
                            } finally {
                                restoreG.dispose();
                            }
                        }
                    }
                    return frames.toArray(new BufferedImage[0]);
                } finally {
                    reader.dispose();
                }
            }
        }
    }

    private static BufferedImage readUncachedImage(String cleanPath) {
        try (InputStream is = ResourceUtil.openStream(cleanPath)) {
            if (is == null) {
                System.err.println("Asset not found: " + cleanPath);
                return null;
            }
            return ImageIO.read(is);
        } catch (IOException e) {
            System.err.println("Error reading asset " + cleanPath + ": " + e.getMessage());
            return null;
        }
    }

    private static int[] readLogicalScreenSize(ImageReader reader) {
        try {
            IIOMetadata streamMeta = reader.getStreamMetadata();
            if (streamMeta == null) {
                return new int[]{0, 0};
            }
            IIOMetadataNode root = (IIOMetadataNode) streamMeta.getAsTree("javax_imageio_gif_stream_1.0");
            var descriptors = root.getElementsByTagName("LogicalScreenDescriptor");
            if (descriptors.getLength() > 0) {
                IIOMetadataNode node = (IIOMetadataNode) descriptors.item(0);
                int w = Integer.parseInt(node.getAttribute("logicalScreenWidth"));
                int h = Integer.parseInt(node.getAttribute("logicalScreenHeight"));
                return new int[]{w, h};
            }
        } catch (RuntimeException | IOException ignored) {
            // Fall back to frame 0 dimensions
        }
        return new int[]{0, 0};
    }

    private record GifFrameMeta(int left, int top, int width, int height, String disposal) {
    }

    private static GifFrameMeta readFrameMeta(IIOMetadata meta, int fallbackW, int fallbackH) {
        int left = 0;
        int top = 0;
        int w = fallbackW;
        int h = fallbackH;
        String disposal = "none";
        if (meta == null) {
            return new GifFrameMeta(left, top, w, h, disposal);
        }
        try {
            IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree("javax_imageio_gif_image_1.0");
            var descList = root.getElementsByTagName("ImageDescriptor");
            if (descList.getLength() > 0) {
                IIOMetadataNode desc = (IIOMetadataNode) descList.item(0);
                left = parseIntAttr(desc, "imageLeftPosition", 0);
                top = parseIntAttr(desc, "imageTopPosition", 0);
                w = parseIntAttr(desc, "imageWidth", fallbackW);
                h = parseIntAttr(desc, "imageHeight", fallbackH);
            }
            var gceList = root.getElementsByTagName("GraphicControlExtension");
            if (gceList.getLength() > 0) {
                IIOMetadataNode gce = (IIOMetadataNode) gceList.item(0);
                String dm = gce.getAttribute("disposalMethod");
                if (dm != null && !dm.isEmpty()) {
                    disposal = dm;
                }
            }
        } catch (RuntimeException ignored) {
            // Use default full-frame replacement metadata
        }
        return new GifFrameMeta(left, top, w, h, disposal);
    }

    private static int parseIntAttr(IIOMetadataNode node, String attr, int fallback) {
        String val = node.getAttribute(attr);
        if (val == null || val.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(val);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static BufferedImage copyImage(BufferedImage src) {
        BufferedImage copy = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = copy.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return copy;
    }
}
