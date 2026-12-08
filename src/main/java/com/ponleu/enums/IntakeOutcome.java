package com.ponleu.enums;

public enum IntakeOutcome {
    CREATED,
    UPDATED,
    UNCHANGED,
    OUTDATED;

    public boolean accepted() {
        return this == CREATED || this == UPDATED;
    }
}
