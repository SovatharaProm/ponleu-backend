package com.ponleu.enums;

public enum Priority {
    LOW,
    MEDIUM,
    HIGH,
    URGENT;

    public Priority raised() {
        return this == URGENT ? URGENT : values()[ordinal() + 1];
    }
}
