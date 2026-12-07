package com.ponleu.integration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("ponleu.camdx")
public record CamdxProperties(
        @NotNull URI baseUrl,
        @NotBlank String clientId,
        @NotBlank String apiKey,
        @NotBlank @Size(min = 32) String pushSecret,
        @NotNull Duration pushMaxClockSkew,
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout,
        @NotBlank String mlvtReturneesPath,
        @NotBlank String idpoorStatusPath,
        @Positive int pageSize,
        @NotNull Duration initialSyncWindow) {
}
