package com.ponleu.identity;

public record OfficerSummary(Long id, String username, String fullName) {

    public static OfficerSummary of(UserAccount account) {
        return new OfficerSummary(account.getId(), account.getUsername(), account.getFullName());
    }
}
