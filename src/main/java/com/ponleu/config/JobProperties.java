package com.ponleu.config;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("ponleu.jobs")
public record JobProperties(
        boolean enabled,
        @NotNull Duration pollInterval,
        @Positive int batchSize,
        @NotNull Duration lease,
        @NotEmpty List<@NotNull Duration> retryDelays) {
}
