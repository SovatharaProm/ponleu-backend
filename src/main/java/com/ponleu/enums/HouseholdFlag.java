package com.ponleu.enums;

public enum HouseholdFlag {
    FEMALE_HEADED("a woman heads the household"),
    ELDERLY_MEMBER("a member is 60 or older"),
    CHILD_MEMBER("a member is under 18"),
    MEMBER_WITH_DISABILITY("a member has a disability");

    private final String description;

    HouseholdFlag(String description) {
        this.description = description;
    }

    public String description() {
        return description;
    }
}
