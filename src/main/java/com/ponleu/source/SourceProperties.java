package com.ponleu.source;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("ponleu.sources")
public record SourceProperties(@NotNull SourceMode mode) {
}
