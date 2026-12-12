package com.ponleu.enums;

public enum RuleCode {
    STILL_EMPLOYED("The person has a job", false),
    IDENTITY_UNKNOWN("The person has no verified national ID", true),
    INCOME_LOST("Lost their job and has no confirmed new one", true);

    private final String description;
    private final boolean visitNeeded;

    RuleCode(String description, boolean visitNeeded) {
        this.description = description;
        this.visitNeeded = visitNeeded;
    }

    public String description() {
        return description;
    }

    public boolean visitNeeded() {
        return visitNeeded;
    }
}
