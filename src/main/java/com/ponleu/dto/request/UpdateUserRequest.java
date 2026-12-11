package com.ponleu.dto.request;

import com.ponleu.enums.Role;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UpdateUserRequest(
        @Size(max = 120) @Pattern(regexp = ".*\\S.*") String fullName,
        @Email @Size(min = 3, max = 254) String email,
        Role role,
        Boolean active,
        @Size(max = 200) List<@NotNull @Pattern(regexp = "^[0-9]{6}$") String> communeCodes) {

    @AssertTrue(message = "send at least one of fullName, email, role, active, communeCodes")
    public boolean isAnyFieldPresent() {
        return fullName != null || email != null || role != null || active != null || communeCodes != null;
    }
}
