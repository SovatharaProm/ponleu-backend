package com.ponleu.enums;

public enum TaskOutcome {
    VISITED,
    NOT_FOUND,
    MOVED_AWAY,
    DECEASED,
    REFUSED,
    DUPLICATE,
    NO_VISIT_NEEDED;

    public boolean afterVisit() {
        return this == VISITED;
    }
}
