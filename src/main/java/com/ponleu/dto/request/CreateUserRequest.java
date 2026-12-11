package com.ponleu.dto.request;

import com.ponleu.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateUserRequest(
        @NotBlank @Pattern(regexp = "^[a-z0-9._-]{3,64}$") String username,
        @NotBlank @Size(max = 120) String fullName,
        @NotBlank @Email @Size(max = 254) String email,
        @NotNull Role role,
        @Size(max = 200) List<@NotNull @Pattern(regexp = "^[0-9]{6}$") String> communeCodes) {

    public List<String> communeCodesOrEmpty() {
        return communeCodes == null ? List.of() : communeCodes;
    }
}
