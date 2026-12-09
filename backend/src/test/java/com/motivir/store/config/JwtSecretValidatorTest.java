package com.motivir.store.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class JwtSecretValidatorTest {

    private static final String STRONG_SECRET = "Zx9Q2mK8pR4tV6wY1sB3nD7fH5jL0cG2";
    private static final String PLACEHOLDER_SECRET = "change_me_at_least_32_characters_long_secret";

    @Test
    void rejectsMissingSecretInProduction() {
        JwtSecretValidator validator = validator("", "prod");

        assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsMissingSecretInStaging() {
        JwtSecretValidator validator = validator(null, "staging");

        assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void allowsMissingSecretInDevelopmentWithAWarning() {
        JwtSecretValidator validator = validator("", "dev");

        assertThatCode(validator::validate).doesNotThrowAnyException();
    }

    @Test
    void rejectsMissingSecretInTheDefaultProfile() {
        JwtSecretValidator validator = validator(null);

        assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void allowsMissingSecretInTheTestProfileWithAWarning() {
        JwtSecretValidator validator = validator(null, "test");

        assertThatCode(validator::validate).doesNotThrowAnyException();
    }

    @Test
    void rejectsShortSecretEvenInDevelopment() {
        JwtSecretValidator validator = validator("too-short", "dev");

        assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsPlaceholderSecretInProduction() {
        JwtSecretValidator validator = validator(PLACEHOLDER_SECRET, "prod");

        assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsPlaceholderSecretInStaging() {
        JwtSecretValidator validator = validator(PLACEHOLDER_SECRET, "staging");

        assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void allowsPlaceholderSecretInDevelopmentWithAWarning() {
        JwtSecretValidator validator = validator(PLACEHOLDER_SECRET, "dev");

        assertThatCode(validator::validate).doesNotThrowAnyException();
    }

    @Test
    void rejectsLowDiversitySecret() {
        JwtSecretValidator validator = validator("a".repeat(40), "prod");

        assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void acceptsAStrongSecretInProduction() {
        JwtSecretValidator validator = validator(STRONG_SECRET, "prod");

        assertThatCode(validator::validate).doesNotThrowAnyException();
    }

    private static JwtSecretValidator validator(String secret, String... activeProfiles) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(activeProfiles);
        return new JwtSecretValidator(new JwtProperties(secret, 60), environment);
    }
}
