package com.ponleu.enums;

public enum RuleCode {
    STILL_EMPLOYED("MLVT says the returnee has a job", false),
    IDENTITY_UNKNOWN("MLVT sent no national ID, so IDPoor cannot be checked", true),
    IDPOOR_UP_TO_DATE("IDPoor is assessing the household, or assessed it on or after the return", false),
    INCOME_LOST("Returned without a confirmed job", true);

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
