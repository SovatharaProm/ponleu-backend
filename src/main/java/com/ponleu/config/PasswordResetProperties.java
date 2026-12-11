package com.ponleu.config;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("ponleu.password-reset")
public record PasswordResetProperties(
        @NotNull URI linkBaseUrl,
        @NotBlank @Email String mailFrom,
        @NotNull Duration tokenTtl) {
}
