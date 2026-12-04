package model.floor.experiment;

/** Specimen species held inside the Floor 3 containment tanks. */
public enum SpecimenType {
    DULLER("/testingenemies/floor3/duller_floor3.gif"),
    FACELING("/testingenemies/floor3/faceling_container.gif"),
    WRETCH("/testingenemies/floor3/wretch_container.gif"),
    DUCK("/testingenemies/floor3/duck_container.gif");

    private final String idleSpritePath;

    SpecimenType(String idleSpritePath) {
        this.idleSpritePath = idleSpritePath;
    }

    public String getIdleSpritePath() {
        return idleSpritePath;
    }
}
