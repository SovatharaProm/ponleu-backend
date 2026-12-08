package com.ponleu.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("ponleu.camdx")
public record CamdxProperties(
        @NotBlank @Size(min = 32) String pushSecret,
        @NotNull Duration pushMaxClockSkew,
        @Positive int maxRecordsPerPush) {
}
