package com.ponleu.identity;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public enum Role {
    SUPER_ADMIN(EnumSet.complementOf(EnumSet.of(Permission.PERSON_DATA_VIEW))),
    ADMIN(EnumSet.complementOf(EnumSet.of(Permission.PERSON_DATA_VIEW))),
    OFFICER(EnumSet.of(Permission.REFERRAL_VIEW, Permission.PERSON_DATA_VIEW));

    private final Set<Permission> permissions;

    Role(EnumSet<Permission> permissions) {
        this.permissions = Collections.unmodifiableSet(permissions);
    }

    public Set<Permission> permissions() {
        return permissions;
    }

    public boolean can(Permission permission) {
        return permissions.contains(permission);
    }

    public boolean canManage(Role target) {
        return switch (this) {
            case SUPER_ADMIN -> target != SUPER_ADMIN;
            case ADMIN -> target == OFFICER;
            case OFFICER -> false;
        };
    }
}
