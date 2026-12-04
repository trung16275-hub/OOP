package screens.effects;

import game.MainGame;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/**
 * Full-screen post-processing blur effect applied when the player is exposed to Floor 2 steam.
 */
public final class SteamScreenEffect {
    private static final int BLUR_SCALE = 8;
    private static final float MAX_BLUR_ALPHA = 0.92f;

    private final int width;
    private final int height;
    private final BufferedImage sceneBuffer;
    private final BufferedImage blurBuffer;

    public SteamScreenEffect() {
        this(MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
    }

    public SteamScreenEffect(int width, int height) {
        this.width = width;
        this.height = height;
        this.sceneBuffer = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        this.blurBuffer = new BufferedImage(
                Math.max(1, width / BLUR_SCALE),
                Math.max(1, height / BLUR_SCALE),
                BufferedImage.TYPE_INT_RGB
        );
    }

    public void render(Graphics2D screen, float strength, Consumer<Graphics2D> renderWorld) {
        float clampedStrength = Math.max(0f, Math.min(1f, strength));
        if (clampedStrength <= 0f) {
            renderWorld.accept(screen);
            return;
        }

        renderSceneOffscreen(screen, renderWorld);
        downsampleToBlurBuffer();
        compositeBlurredOverlay(screen, clampedStrength);
    }

    private void renderSceneOffscreen(Graphics2D reference, Consumer<Graphics2D> renderWorld) {
        Graphics2D sceneG = sceneBuffer.createGraphics();
        try {
            sceneG.setRenderingHints(reference.getRenderingHints());
            renderWorld.accept(sceneG);
        } finally {
            sceneG.dispose();
        }
    }

    private void downsampleToBlurBuffer() {
        Graphics2D blurG = blurBuffer.createGraphics();
        try {
            blurG.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            blurG.drawImage(sceneBuffer, 0, 0, blurBuffer.getWidth(), blurBuffer.getHeight(), null);
        } finally {
            blurG.dispose();
        }
    }

    private void compositeBlurredOverlay(Graphics2D screen, float strength) {
        screen.drawImage(sceneBuffer, 0, 0, null);
        Graphics2D overlay = (Graphics2D) screen.create();
        try {
            overlay.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            overlay.setComposite(AlphaComposite.SrcOver.derive(MAX_BLUR_ALPHA * strength));
            overlay.drawImage(blurBuffer, 0, 0, width, height, null);
        } finally {
            overlay.dispose();
        }
    }
}
