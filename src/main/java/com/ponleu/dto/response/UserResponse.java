package com.ponleu.dto.response;

import com.ponleu.entity.UserAccount;
import com.ponleu.enums.Role;
import java.time.OffsetDateTime;

public record UserResponse(Long id, String username, String fullName, Role role, boolean active, OffsetDateTime createdAt) {

    public static UserResponse of(UserAccount account) {
        return new UserResponse(account.getId(), account.getUsername(), account.getFullName(), account.getRole(),
                account.isActive(), account.getCreatedAt());
    }
}
