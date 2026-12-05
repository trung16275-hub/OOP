package map;

import java.awt.*;

/** Visual and lighting identity for each dungeon floor. */
public enum FloorTheme {
    LEVEL_0_LOBBY(1, "The Lobby", "/floors/floor1/tiles/",
            new Color(18, 15, 2, 155), new Color(255, 244, 188)),
    LEVEL_2_PIPEDREAM(2, "Pipe Dreams", "/floors/floor2/tiles/",
            new Color(26, 15, 10, 170), new Color(255, 190, 120)),
    LEVEL_3_OFFICE(3, "The Office", "/floors/floor3/tiles/",
            new Color(8, 12, 18, 155), new Color(220, 238, 255));

    private final int floorLevel;
    private final String floorName;
    private final String assetsPath;
    private final Color ambientDarkness;
    private final Color lightTint;

    FloorTheme(int floorLevel, String floorName, String assetsPath,
               Color ambientDarkness, Color lightTint) {
        this.floorLevel = floorLevel;
        this.floorName = floorName;
        this.assetsPath = assetsPath;
        this.ambientDarkness = ambientDarkness;
        this.lightTint = lightTint;
    }

    public int getFloorLevel() { return floorLevel; }
    public String getFloorName() { return floorName; }
    public String getAssetsPath() { return assetsPath; }
    public Color getAmbientDarkness() { return ambientDarkness; }
    public Color getLightTint() { return lightTint; }

}
