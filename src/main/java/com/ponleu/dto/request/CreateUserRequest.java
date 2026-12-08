package com.ponleu.dto.request;

import com.ponleu.enums.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank @Pattern(regexp = "^[a-z0-9._-]{3,64}$") String username,
        @NotBlank @Size(max = 120) String fullName,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotNull Role role) {
}
