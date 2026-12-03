package screens;

import game.MainGame;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

final class SteamScreenEffect {
    private static final int WIDTH = MainGame.WINDOW_WIDTH;
    private static final int HEIGHT = MainGame.WINDOW_HEIGHT;
    private static final int BLUR_SCALE = 8;

    private final BufferedImage scene = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
    private final BufferedImage blur = new BufferedImage(WIDTH / BLUR_SCALE, HEIGHT / BLUR_SCALE,
            BufferedImage.TYPE_INT_RGB);

    void render(Graphics2D screen, float strength, Consumer<Graphics2D> renderWorld) {
        Graphics2D sceneG = scene.createGraphics();
        try {
            sceneG.setRenderingHints(screen.getRenderingHints());
            renderWorld.accept(sceneG);
        } finally {
            sceneG.dispose();
        }

        Graphics2D blurG = blur.createGraphics();
        try {
            blurG.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            blurG.drawImage(scene, 0, 0, blur.getWidth(), blur.getHeight(), null);
        } finally {
            blurG.dispose();
        }

        screen.drawImage(scene, 0, 0, null);
        Graphics2D blurred = (Graphics2D) screen.create();
        try {
            blurred.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            blurred.setComposite(AlphaComposite.SrcOver.derive(0.92f * strength));
            blurred.drawImage(blur, 0, 0, WIDTH, HEIGHT, null);
        } finally {
            blurred.dispose();
        }
    }
}
