package com.ponleu.dto.response;

import com.ponleu.entity.UserAccount;

public record AssignedOfficer(Long id, String username, String fullName, long openTasks) {

    public static AssignedOfficer of(UserAccount account, long openTasks) {
        return new AssignedOfficer(account.getId(), account.getUsername(), account.getFullName(), openTasks);
    }
}
