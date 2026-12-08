package com.ponleu.enums;

public enum ReturnReason {
    JOB_LOSS("job loss"),
    CONTRACT_ENDED("end of contract"),
    BORDER_CONFLICT("border conflict"),
    DEPORTED("deportation"),
    FAMILY_REASONS("family reasons"),
    OTHER("other reasons");

    private final String description;

    ReturnReason(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}
