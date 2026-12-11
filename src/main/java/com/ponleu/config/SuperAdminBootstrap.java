package com.ponleu.config;

import com.ponleu.entity.UserAccount;
import com.ponleu.enums.Role;
import com.ponleu.repository.UserRepository;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Component
public class SuperAdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrap.class);
    private static final String DEFAULT_FULL_NAME = "Super Administrator";

    private final BootstrapProperties properties;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public SuperAdminBootstrap(BootstrapProperties properties, UserRepository users, PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByRole(Role.SUPER_ADMIN)) {
            return;
        }
        if (!properties.configured()) {
            log.warn("No super admin exists. Set BOOTSTRAP_SUPER_ADMIN_USERNAME and BOOTSTRAP_SUPER_ADMIN_PASSWORD to create one.");
            return;
        }
        String username = properties.superAdminUsername().trim().toLowerCase(Locale.ROOT);
        if (users.existsByUsername(username)) {
            log.warn("Cannot bootstrap super admin: username {} is already used by another role", username);
            return;
        }
        String fullName = StringUtils.hasText(properties.superAdminFullName()) ? properties.superAdminFullName() : DEFAULT_FULL_NAME;
        String email = StringUtils.hasText(properties.superAdminEmail()) ? properties.superAdminEmail().trim().toLowerCase(Locale.ROOT) : null;
        users.save(new UserAccount(username, passwordEncoder.encode(properties.superAdminPassword()), false, fullName, email, Role.SUPER_ADMIN, null));
        log.info("Created super admin {}", username);
    }
}
