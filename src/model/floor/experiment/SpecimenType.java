package model.floor.experiment;

/** Specimen species held inside the Floor 3 containment tanks. */
public enum SpecimenType {
    DULLER("/floors/floor3/specimens/duller_floor3.gif"),
    FACELING("/floors/floor3/specimens/faceling_container.gif"),
    WRETCH("/floors/floor3/specimens/wretch_container.gif"),
    DUCK("/floors/floor3/specimens/duck_container.gif");

    private final String idleSpritePath;

    SpecimenType(String idleSpritePath) {
        this.idleSpritePath = idleSpritePath;
    }

    public String getIdleSpritePath() {
        return idleSpritePath;
    }
}
