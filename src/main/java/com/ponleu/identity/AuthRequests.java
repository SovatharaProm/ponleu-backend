package com.ponleu.identity;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class AuthRequests {

    private AuthRequests() {
    }

    public record Login(@NotBlank @Size(max = 64) String username, @NotBlank @Size(max = 72) String password) {
    }

    public record RefreshTokenRequest(@JsonProperty("refresh_token") String refreshToken) {
    }

    public record TokenResponse(
            @JsonProperty("token_type") String tokenType,
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("expires_in") long expiresIn,
            @JsonProperty("refresh_token") String refreshToken,
            @JsonProperty("refresh_token_expires_in") long refreshTokenExpiresIn) {
    }

    public record CreateUser(
            @NotBlank @Pattern(regexp = "^[a-z0-9._-]{3,64}$") String username,
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotNull Role role) {
    }

    public record UpdateStatus(@NotNull Boolean active) {
    }

    public record AssignVillages(@NotEmpty @Size(max = 500) List<@NotNull @Positive Long> villageIds) {
    }

    public record ReplaceVillages(@NotNull @Size(max = 500) List<@NotNull @Positive Long> villageIds) {
    }

    public record AssignCommunes(@NotEmpty @Size(max = 200) List<@NotNull @Pattern(regexp = "^[0-9]{6}$") String> communeCodes) {
    }
}
