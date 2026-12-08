package com.ponleu.enums;

public enum TaskStatus {
    PENDING,
    IN_PROGRESS,
    ON_HOLD,
    COMPLETED;

    public boolean isOpen() {
        return this != COMPLETED;
    }
}
