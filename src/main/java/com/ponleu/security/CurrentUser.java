package com.ponleu.security;

import com.ponleu.entity.UserAccount;
import com.ponleu.enums.Permission;
import com.ponleu.enums.Role;

public record CurrentUser(Long id, String username, String fullName, Role role) {

    public static final String REQUEST_ATTRIBUTE = CurrentUser.class.getName();

    public static CurrentUser of(UserAccount account) {
        return new CurrentUser(account.getId(), account.getUsername(), account.getFullName(), account.getRole());
    }

    public boolean can(Permission permission) {
        return role.can(permission);
    }
}
