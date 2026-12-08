package com.ponleu.config;

import com.ponleu.enums.SourceCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("ponleu.camdx")
public record CamdxProperties(
        @NotNull Duration pushMaxClockSkew,
        @Positive int maxRecordsPerPush,
        @NotEmpty List<@NotNull @Valid Client> clients,
        @NotNull @Valid Outbound outbound) {

    public record Client(@NotBlank String clientId, @NotNull SourceCode source, @NotBlank @Size(min = 32) String secret) {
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
