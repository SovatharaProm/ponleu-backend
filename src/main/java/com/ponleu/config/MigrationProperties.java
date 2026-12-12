package com.ponleu.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("ponleu.migration")
public record MigrationProperties(boolean fresh) {
}
