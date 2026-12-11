package com.ponleu.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("ponleu.security")
public record SecurityProperties(
        @NotBlank @Size(min = 32) String jwtSecret,
        @NotNull Duration accessTokenTtl,
        @NotNull Duration refreshTokenTtl,
        @NotNull Duration refreshTokenPurgeInterval) {

    @AssertTrue(message = "access-token-ttl must be positive and refresh-token-ttl longer than it")
    public boolean isLifetimeOrderValid() {
        if (accessTokenTtl == null || refreshTokenTtl == null) {
            return true;
        }
        return accessTokenTtl.isPositive() && refreshTokenTtl.compareTo(accessTokenTtl) > 0;
    }
}
