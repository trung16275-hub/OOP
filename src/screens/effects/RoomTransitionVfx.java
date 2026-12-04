package screens.effects;

import game.MainGame;
import screens.AssetLoader;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Full-screen VHS static & tape-cut transition effect played when crossing room doors. */
public final class RoomTransitionVfx {
    private static final int VHS_GRAIN_FRAME_COUNT = 4;
    private static final double ROOM_TRANSITION_DURATION_SEC = 0.40;
    private static final double VHS_FRAME_DURATION_SEC = 0.055;

    private final BufferedImage[] vhsGrainFrames;
    private double elapsedSec;
    private double remainingSec;

    public RoomTransitionVfx() {
        this.vhsGrainFrames = loadVhsGrainFrames();
    }

    public void trigger() {
        elapsedSec = 0.0;
        remainingSec = ROOM_TRANSITION_DURATION_SEC;
    }

    public void clear() {
        elapsedSec = 0.0;
        remainingSec = 0.0;
    }

    public boolean isActive() {
        return remainingSec > 0.0;
    }

    public void update(double deltaSeconds) {
        if (remainingSec <= 0.0 || deltaSeconds <= 0.0) {
            return;
        }
        elapsedSec += deltaSeconds;
        remainingSec = Math.max(0.0, remainingSec - deltaSeconds);
    }

    public void render(Graphics2D g2) {
        if (remainingSec <= 0.0 || vhsGrainFrames.length == 0) {
            return;
        }

        double progress = Math.min(1.0, elapsedSec / ROOM_TRANSITION_DURATION_SEC);
        float fade = (float) Math.pow(1.0 - progress, 1.25);
        int frameIndex = (int) (elapsedSec / VHS_FRAME_DURATION_SEC) % vhsGrainFrames.length;
        BufferedImage frame = vhsGrainFrames[frameIndex];

        Graphics2D vfxG = (Graphics2D) g2.create();
        try {
            // Brief VHS tape-cut dip at the start of the room change
            int dipAlpha = (int) Math.round(110.0 * Math.pow(1.0 - progress, 2.2));
            if (dipAlpha > 0) {
                vfxG.setColor(new Color(8, 10, 8, Math.min(255, dipAlpha)));
                vfxG.fillRect(0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT);
            }

            // Primary VHS grain + tracking bar pass
            vfxG.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, fade))));
            vfxG.drawImage(frame, 0, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, null);

            // Secondary boosted grain pass so static and tracking bar read clearly across bright/dark rooms
            float boostAlpha = Math.max(0f, Math.min(1f, fade * 0.85f));
            if (boostAlpha > 0.05f) {
                int jitterX = progress < 0.4 ? (frameIndex % 2 == 0 ? -3 : 3) : 0;
                vfxG.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, boostAlpha));
                vfxG.drawImage(frame, jitterX, 0, MainGame.WINDOW_WIDTH, MainGame.WINDOW_HEIGHT, null);
            }
        } finally {
            vfxG.dispose();
        }
    }

    private static BufferedImage[] loadVhsGrainFrames() {
        List<BufferedImage> loaded = new ArrayList<>(VHS_GRAIN_FRAME_COUNT);
        for (int i = 0; i < VHS_GRAIN_FRAME_COUNT; i++) {
            BufferedImage frame = AssetLoader.loadImage("/vfx/overlays/vfx_vhs_grain_" + i + ".png");
            if (frame != null) {
                loaded.add(frame);
            }
        }
        return loaded.toArray(new BufferedImage[0]);
    }
}
