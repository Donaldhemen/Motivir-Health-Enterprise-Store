package com.motivir.store.config;

import jakarta.annotation.PostConstruct;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Fails fast when the database password is missing or too weak for the active profile.
 *
 * <p>A password must always be at least 16 characters when present. Missing or placeholder
 * passwords are rejected unless the {@code dev} or {@code test} profile is active, so the default
 * profile is treated as protected. In {@code dev}/{@code test} they are allowed but logged as
 * warnings so local development can boot before secrets are provisioned. The password value is
 * never logged.
 */
@Component
public class DatabasePasswordValidator {

    private static final Logger log = LoggerFactory.getLogger(DatabasePasswordValidator.class);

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
            "default-password");

    private final Environment environment;

    public DatabasePasswordValidator(Environment environment) {
        this.environment = environment;
    }

    @PostConstruct
    public void validate() {
        String password = System.getProperty("DB_PASSWORD");
        if (password == null || password.isBlank()) {
            password = System.getenv("DB_PASSWORD");
        }
        boolean lenientProfile =
                environment.matchesProfiles("dev") || environment.matchesProfiles("test");
        boolean explicitlyProtected =
                environment.matchesProfiles("prod") || environment.matchesProfiles("staging");
        boolean protectedProfile = explicitlyProtected || !lenientProfile;

        if (password == null || password.isBlank()) {
            if (protectedProfile) {
                throw new IllegalStateException(
                        "DB_PASSWORD must be set unless the dev or test profile is active. "
                                + "Use a strong password.");
            }
            log.warn("DB_PASSWORD is not configured; database connection will fail until it is set. "
                    + "Use a strong password.");
            return;
        }

        if (password.length() < MIN_PASSWORD_LENGTH) {
            if (protectedProfile) {
                throw new IllegalStateException(
                        "DB_PASSWORD must be at least " + MIN_PASSWORD_LENGTH + " characters (configured: " + password.length() + "). "
                                + "Use a strong password.");
            }
            log.warn("DB_PASSWORD must be at least {} characters (configured: {}). Use a strong password.",
                    MIN_PASSWORD_LENGTH, password.length());
        }

        if (containsPlaceholder(password)) {
            if (protectedProfile) {
                throw new IllegalStateException(
                        "DB_PASSWORD looks like a placeholder and must not be used in production. "
                                + "Use a strong password.");
            }
            log.warn("DB_PASSWORD looks like a placeholder; replace it before deployment. "
                    + "Use a strong password.");
        }

        long distinctCharacters = password.chars().distinct().count();
        if (distinctCharacters < MIN_DISTINCT_CHARACTERS) {
            if (protectedProfile) {
                throw new IllegalStateException(
                        "DB_PASSWORD must contain at least " + MIN_DISTINCT_CHARACTERS + " distinct characters (configured: " + distinctCharacters + ").");
            }
            log.warn("DB_PASSWORD must contain at least {} distinct characters (configured: {}). Use a strong password.",
                    MIN_DISTINCT_CHARACTERS, distinctCharacters);
        }

        int characterClasses = countCharacterClasses(password);
        if (characterClasses < MIN_CHARACTER_CLASSES) {
            if (protectedProfile) {
                throw new IllegalStateException(
                        "DB_PASSWORD must contain characters from at least " + MIN_CHARACTER_CLASSES + " of 4 classes: uppercase, lowercase, digit, special (configured: " + characterClasses + ").");
            }
            log.warn("DB_PASSWORD must contain characters from at least {} of 4 classes: uppercase, lowercase, digit, special (configured: {}). Use a strong password.",
                    MIN_CHARACTER_CLASSES, characterClasses);
        }

        log.info("Database password configuration validated ({} characters).", password.length());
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
}