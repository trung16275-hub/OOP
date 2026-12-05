package map;

import java.awt.Color;

/** Visual, lighting, and key-progression identity for each dungeon floor. */
public enum FloorTheme {
    LEVEL_0_LOBBY(1, "Tầng 1: Tiền Sảnh", "/floor1/tiles/", 3,
            new Color(18, 15, 2, 155), new Color(255, 244, 188)),
    LEVEL_2_PIPEDREAM(2, "Tầng 2: Đường Ống Hơi", "/floor2/tiles/", 3,
            new Color(26, 15, 10, 170), new Color(255, 190, 120)),
    LEVEL_3_OFFICE(3, "Tầng 3: Văn Phòng Thí Nghiệm", "/floor3/tiles/", 5,
            new Color(8, 12, 18, 155), new Color(220, 238, 255));

    private final int floorLevel;
    private final String floorName;
    private final String assetsPath;
    private final int keysRequired;
    private final Color ambientDarkness;
    private final Color lightTint;

    FloorTheme(int floorLevel, String floorName, String assetsPath, int keysRequired,
               Color ambientDarkness, Color lightTint) {
        this.floorLevel = floorLevel;
        this.floorName = floorName;
        this.assetsPath = assetsPath;
        this.keysRequired = keysRequired;
        this.ambientDarkness = ambientDarkness;
        this.lightTint = lightTint;
    }

    /** Resolves a numeric floor level (1–3) to its corresponding {@link FloorTheme}. */
    public static FloorTheme fromFloorLevel(int floorLevel) {
        return switch (floorLevel) {
            case 2 -> LEVEL_2_PIPEDREAM;
            case 3 -> LEVEL_3_OFFICE;
            default -> LEVEL_0_LOBBY;
        };
    }

    public int getFloorLevel() { return floorLevel; }
    public String getFloorName() { return floorName; }
    public String getAssetsPath() { return assetsPath; }
    public int getKeysRequired() { return keysRequired; }
    public Color getAmbientDarkness() { return ambientDarkness; }
    public Color getLightTint() { return lightTint; }

}
