package com.ponleu.dto.response;

import com.ponleu.entity.UserAccount;

public record OfficerSummary(Long id, String username, String fullName) {

    public static OfficerSummary of(UserAccount account) {
        return new OfficerSummary(account.getId(), account.getUsername(), account.getFullName());
    }

    public static OfficerSummary ofNullable(UserAccount account) {
        return account == null ? null : of(account);
    }
}
