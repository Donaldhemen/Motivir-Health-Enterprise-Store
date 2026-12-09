package com.motivir.store.config;

import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Fails fast when the JWT signing secret is missing or too weak for the active profile.
 *
 * <p>A secret must always be at least 32 bytes when present. Missing or placeholder secrets are
 * rejected unless the {@code dev} or {@code test} profile is active, so the default profile is
 * treated as protected. In {@code dev}/{@code test} they are allowed but logged as warnings so
 * local development can boot before secrets are provisioned. The secret value is never logged.
 */
@Component
public class JwtSecretValidator {

    private static final Logger log = LoggerFactory.getLogger(JwtSecretValidator.class);

    private static final int MIN_SECRET_BYTES = 32;
    private static final int MIN_DISTINCT_CHARACTERS = 8;
    private static final List<String> PLACEHOLDER_MARKERS = List.of(
            "change_me",
            "changeme",
            "change-me",
            "replace_me",
            "replace-me",
            "your_secret",
            "your-secret",
            "placeholder",
            "example",
            "password",
            "letmein",
            "insecure",
            "default_secret",
            "default-secret");

    private final JwtProperties properties;
    private final Environment environment;

    public JwtSecretValidator(JwtProperties properties, Environment environment) {
        this.properties = properties;
        this.environment = environment;
    }

    @PostConstruct
    public void validate() {
        String secret = properties.secret();
        boolean lenientProfile =
                environment.matchesProfiles("dev") || environment.matchesProfiles("test");
        boolean explicitlyProtected =
                environment.matchesProfiles("prod") || environment.matchesProfiles("staging");
        boolean protectedProfile = explicitlyProtected || !lenientProfile;

        if (secret == null || secret.isBlank()) {
            if (protectedProfile) {
                throw new IllegalStateException(
                        "JWT_SECRET must be set unless the dev or test profile is active. "
                                + "Generate one with: openssl rand -base64 48");
            }
            log.warn("JWT_SECRET is not configured; token generation will fail until it is set. "
                    + "Generate one with: openssl rand -base64 48");
            return;
        }

        int secretBytes = secret.getBytes(StandardCharsets.UTF_8).length;
        if (secretBytes < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET must be at least 32 bytes (configured: " + secretBytes + "). "
                            + "Generate one with: openssl rand -base64 48");
        }

        if (containsPlaceholder(secret)) {
            if (protectedProfile) {
                throw new IllegalStateException(
                        "JWT_SECRET looks like a placeholder and must not be used in prod/staging. "
                                + "Generate one with: openssl rand -base64 48");
            }
            log.warn("JWT_SECRET looks like a placeholder; replace it before deployment. "
                    + "Generate one with: openssl rand -base64 48");
        }

        long distinctCharacters = secret.chars().distinct().count();
        if (distinctCharacters < MIN_DISTINCT_CHARACTERS) {
            throw new IllegalStateException(
                    "JWT_SECRET does not contain enough distinct characters; use a random secret. "
                            + "Generate one with: openssl rand -base64 48");
        }

        log.info("JWT secret configuration validated ({} bytes).", secretBytes);
    }

    private static boolean containsPlaceholder(String secret) {
        String lowerCaseSecret = secret.toLowerCase(Locale.ROOT);
        return PLACEHOLDER_MARKERS.stream().anyMatch(lowerCaseSecret::contains);
    }
}
