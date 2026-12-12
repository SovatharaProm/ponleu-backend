package com.ponleu.enums;

public enum IdpoorStanding {
    REGISTERED,
    ASSESSMENT_IN_PROGRESS,
    NOT_REGISTERED;

    public boolean referralAllowed() {
        return this == NOT_REGISTERED;
    }
}
