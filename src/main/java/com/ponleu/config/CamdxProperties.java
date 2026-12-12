package com.ponleu.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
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
        @NotNull @Valid Push push,
        @NotNull @Valid Inbound inbound,
        @NotNull @Valid Outbound outbound) {

    public record Push(
            @NotBlank String mosvyClientId,
            @NotBlank @Size(min = 32) String mosvySecret,
            @NotNull Duration maxClockSkew) {
    }

    public record Inbound(
            @NotNull URI baseUrl,
            @NotBlank String secret,
            @Positive @Max(100) int pageSize,
            @NotNull Duration connectTimeout,
            @NotNull Duration readTimeout) {
    }

    public record Outbound(
            String baseUrl,
            String clientId,
            String apiKey,
            @NotBlank String mlvtPath,
            @NotBlank String idpoorPath,
            @NotNull Duration connectTimeout,
            @NotNull Duration readTimeout) {

        public boolean enabled() {
            return baseUrl != null && !baseUrl.isBlank();
        }

        @AssertTrue(message = "set CAMDX_CLIENT_ID and CAMDX_API_KEY when CAMDX_BASE_URL is set")
        public boolean isComplete() {
            return !enabled() || clientId != null && !clientId.isBlank() && apiKey != null && !apiKey.isBlank();
        }
    }
}
