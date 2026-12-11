package com.ponleu.config;

import jakarta.validation.constraints.AssertTrue;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("ponleu.bootstrap")
public record BootstrapProperties(String superAdminUsername, String superAdminPassword, String superAdminFullName, String superAdminEmail) {

    private static final int MIN_PASSWORD_LENGTH = 12;

    public boolean configured() {
        return StringUtils.hasText(superAdminUsername) && StringUtils.hasText(superAdminPassword);
    }

    @AssertTrue(message = "BOOTSTRAP_SUPER_ADMIN_PASSWORD must be at least 12 characters when a username is set")
    public boolean isPasswordStrongEnough() {
        return !StringUtils.hasText(superAdminUsername)
                || (superAdminPassword != null && superAdminPassword.length() >= MIN_PASSWORD_LENGTH);
    }
}
