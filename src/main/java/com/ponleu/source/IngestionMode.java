package com.ponleu.source;

public enum IngestionMode {
    PULL,
    PUSH,
    PULL_AND_PUSH,
    ON_DEMAND,
    MANUAL;

    public boolean supportsPull() {
        return this == PULL || this == PULL_AND_PUSH;
    }

    public boolean supportsPush() {
        return this == PUSH || this == PULL_AND_PUSH;
    }
}
