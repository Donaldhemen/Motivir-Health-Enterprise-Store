package com.motivir.store.bootstrap;

import com.motivir.store.config.AppProperties;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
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

    private static final int MIN_PASSWORD_LENGTH = 16;
    private static final int MIN_DISTINCT_CHARACTERS = 8;
    private static final int MIN_CHARACTER_CLASSES = 3;
    private static final String SPECIAL_CHARACTERS = "!@#$%^&*()_+-=[]{}|;:,.<>?";
    private static final List<String> PLACEHOLDER_MARKERS = List.of(
            "change_me",
            "changeme",
            "change-me",
            "replace_me",
            "replace-me",
            "your_password",
            "your-password",
            "placeholder",
            "example",
            "password",
            "letmein",
            "insecure",
            "default_password",
            "default-password",
            "admin123");

    private final AppProperties appProperties;
    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    public AdminSeedRunner(
            AppProperties appProperties,
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            Environment environment) {
        this.appProperties = appProperties;
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        String email = appProperties.admin() != null ? appProperties.admin().email() : null;
        String rawPassword = appProperties.admin() != null ? appProperties.admin().password() : null;

        boolean lenientProfile = environment.matchesProfiles("dev") || environment.matchesProfiles("test");
        boolean explicitlyProtected = environment.matchesProfiles("prod") || environment.matchesProfiles("staging");
        boolean protectedProfile = explicitlyProtected || !lenientProfile;

        if (isBlank(email) || isBlank(rawPassword)) {
            if (protectedProfile) {
                throw new IllegalStateException(
                        "ADMIN_EMAIL and ADMIN_PASSWORD must be configured in production profiles. "
                                + "Set both to seed the initial administrator.");
            }
            log.warn("ADMIN_EMAIL or ADMIN_PASSWORD is not configured; skipping initial admin user seed.");
            return;
        }

        validateAdminPassword(rawPassword);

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

    private void validateAdminPassword(String password) {
        boolean lenientProfile = environment.matchesProfiles("dev") || environment.matchesProfiles("test");
        boolean explicitlyProtected = environment.matchesProfiles("prod") || environment.matchesProfiles("staging");
        boolean protectedProfile = explicitlyProtected || !lenientProfile;

        if (password.length() < MIN_PASSWORD_LENGTH) {
            String message = "ADMIN_PASSWORD must be at least " + MIN_PASSWORD_LENGTH + " characters (configured: " + password.length() + ").";
            if (protectedProfile) {
                throw new IllegalStateException(message + " Use a strong password.");
            }
            log.warn("{} Use a strong password.", message);
        }

        if (containsPlaceholder(password)) {
            String message = "ADMIN_PASSWORD looks like a placeholder and must not be used in production.";
            if (protectedProfile) {
                throw new IllegalStateException(message + " Use a strong password.");
            }
            log.warn("{} Use a strong password.", message);
        }

        long distinctCharacters = password.chars().distinct().count();
        if (distinctCharacters < MIN_DISTINCT_CHARACTERS) {
            String message = "ADMIN_PASSWORD must contain at least " + MIN_DISTINCT_CHARACTERS + " distinct characters (configured: " + distinctCharacters + ").";
            if (protectedProfile) {
                throw new IllegalStateException(message);
            }
            log.warn(message);
        }

        int characterClasses = countCharacterClasses(password);
        if (characterClasses < MIN_CHARACTER_CLASSES) {
            String message = "ADMIN_PASSWORD must contain characters from at least " + MIN_CHARACTER_CLASSES + " of 4 classes: uppercase, lowercase, digit, special (configured: " + characterClasses + ").";
            if (protectedProfile) {
                throw new IllegalStateException(message);
            }
            log.warn(message);
        }
    }

    private static int countCharacterClasses(String password) {
        boolean hasUpper = false;
        boolean hasLower = false;
        boolean hasDigit = false;
        boolean hasSpecial = false;

        for (char c : password.toCharArray()) {
            if (Character.isUpperCase(c)) {
                hasUpper = true;
            } else if (Character.isLowerCase(c)) {
                hasLower = true;
            } else if (Character.isDigit(c)) {
                hasDigit = true;
            } else if (SPECIAL_CHARACTERS.indexOf(c) >= 0) {
                hasSpecial = true;
            }
        }

        int count = 0;
        if (hasUpper) count++;
        if (hasLower) count++;
        if (hasDigit) count++;
        if (hasSpecial) count++;
        return count;
    }

    private static boolean containsPlaceholder(String password) {
        String lowerCasePassword = password.toLowerCase(Locale.ROOT);
        return PLACEHOLDER_MARKERS.stream().anyMatch(lowerCasePassword::contains);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

