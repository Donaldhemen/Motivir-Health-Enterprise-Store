package com.motivir.store.bootstrap;

import com.motivir.store.config.AppProperties;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Seeds the initial ADMIN user from ADMIN_EMAIL and ADMIN_PASSWORD environment variables
 * only when no ADMIN account exists yet. Never logs the password.
 */
@Component
public class AdminSeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeedRunner.class);

    private final AppProperties appProperties;
    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    public AdminSeedRunner(
            AppProperties appProperties,
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder) {
        this.appProperties = appProperties;
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        String email = appProperties.admin() != null ? appProperties.admin().email() : null;
        String rawPassword = appProperties.admin() != null ? appProperties.admin().password() : null;

        if (isBlank(email) || isBlank(rawPassword)) {
            log.warn("ADMIN_EMAIL or ADMIN_PASSWORD is not configured; skipping initial admin user seed.");
            return;
        }

        Integer existingAdmins = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE role = 'ADMIN'", Integer.class);
        if (existingAdmins != null && existingAdmins > 0) {
            return;
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        String passwordHash = passwordEncoder.encode(rawPassword);
        jdbcTemplate.update(
                "INSERT INTO users (name, email, password_hash, role) VALUES (?, ?, ?, 'ADMIN')",
                "Motivir Admin",
                normalizedEmail,
                passwordHash);
        log.info("Created initial ADMIN account for {}", normalizedEmail);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

