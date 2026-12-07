package com.ponleu.integration;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("ponleu.sync")
public record SyncProperties(boolean enabled, @NotNull Duration schedulerInterval) {
}
