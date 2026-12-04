package model.prop;

public enum SpecimenType {
    DULLER("/testingenemies/floor3/duller_floor3.png"),
    FACELING("/testingenemies/floor3/faceling_container.png"),
    WRETCH("/testingenemies/floor3/wretch_container.png"),
    DUCK("/testingenemies/floor3/duck_container.png");

    private final String idlePath;
    SpecimenType(String containerSheetPath) {
        this.idlePath = containerSheetPath;
    }

    String getIdleSpritePath() {
        return idlePath;
    }
}
