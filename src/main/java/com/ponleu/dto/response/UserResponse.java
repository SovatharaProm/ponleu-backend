package com.ponleu.dto.response;

import com.ponleu.entity.UserAccount;
import com.ponleu.enums.Role;
import java.time.OffsetDateTime;

public record UserResponse(Long id, String username, String fullName, String email, Role role, boolean active, boolean mustChangePassword,
                           OffsetDateTime createdAt, OffsetDateTime suspendedAt, String suspensionReason) {

    public static UserResponse of(UserAccount account) {
        return new UserResponse(account.getId(), account.getUsername(), account.getFullName(), account.getEmail(), account.getRole(),
                account.isActive(), account.hasTemporaryPassword(), account.getCreatedAt(), account.getSuspendedAt(), account.getSuspensionReason());
    }
}
