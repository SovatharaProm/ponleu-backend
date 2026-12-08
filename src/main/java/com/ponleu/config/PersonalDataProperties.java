package com.ponleu.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("ponleu.personal-data")
public record PersonalDataProperties(@NotBlank @Size(min = 32) String secret) {
}
