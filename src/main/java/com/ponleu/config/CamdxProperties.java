package com.ponleu.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("ponleu.camdx")
public record CamdxProperties(
        @NotNull @Valid Inbound inbound,
        @NotNull @Valid Outbound outbound) {

    public record Inbound(
            @NotNull URI baseUrl,
            @NotBlank String secret,
            boolean syncEnabled,
            @NotNull Duration syncInterval,
            @Positive @Max(100) int pageSize,
            @NotNull Duration connectTimeout,
            @NotNull Duration readTimeout) {
    }

    public record Outbound(
            @NotNull URI baseUrl,
            @NotBlank String clientId,
            @NotBlank String apiKey,
            @NotBlank String mlvtPath,
            @NotBlank String idpoorPath,
            @NotNull Duration connectTimeout,
            @NotNull Duration readTimeout) {
    }
}
