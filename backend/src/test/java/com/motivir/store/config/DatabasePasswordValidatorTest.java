package com.motivir.store.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class DatabasePasswordValidatorTest {

    // Meets new policy: 18 chars, 4 classes (upper, lower, digit, special), 14 distinct chars
    private static final String STRONG_PASSWORD = "StrongDbPass123!!";
    // Meets length but only 1 class (lowercase)
    private static final String LOW_DIVERSITY_PASSWORD = "a".repeat(16);
    // Meets length, 2 classes (lower, digit) - needs 3
    private static final String TWO_CLASS_PASSWORD = "aaaaaaaaaaaaaaaa1";
    // Meets length, 3 classes (lower, upper, digit) - no special
    private static final String THREE_CLASS_NO_SPECIAL = "Aaaaaaaaaaaaaaa1";
    // Placeholder
    private static final String PLACEHOLDER_PASSWORD = "change_me_db_password";

    @Test
    void rejectsMissingPasswordInProduction() {
        System.clearProperty("DB_PASSWORD");
        try {
            DatabasePasswordValidator validator = validator("prod");
            assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void rejectsMissingPasswordInStaging() {
        System.clearProperty("DB_PASSWORD");
        try {
            DatabasePasswordValidator validator = validator("staging");
            assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void allowsMissingPasswordInDevelopmentWithWarning() {
        System.clearProperty("DB_PASSWORD");
        try {
            DatabasePasswordValidator validator = validator("dev");
            assertThatCode(validator::validate).doesNotThrowAnyException();
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void rejectsMissingPasswordInDefaultProfile() {
        System.clearProperty("DB_PASSWORD");
        try {
            DatabasePasswordValidator validator = validator();
            assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void allowsMissingPasswordInTestProfileWithWarning() {
        System.clearProperty("DB_PASSWORD");
        try {
            DatabasePasswordValidator validator = validator("test");
            assertThatCode(validator::validate).doesNotThrowAnyException();
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void allowsShortPasswordInDevelopmentWithWarning() {
        System.setProperty("DB_PASSWORD", "short");
        try {
            DatabasePasswordValidator validator = validator("dev");
            assertThatCode(validator::validate).doesNotThrowAnyException();
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void rejectsShortPasswordInProduction() {
        System.setProperty("DB_PASSWORD", "short");
        try {
            DatabasePasswordValidator validator = validator("prod");
            assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void rejectsPlaceholderPasswordInProduction() {
        System.setProperty("DB_PASSWORD", PLACEHOLDER_PASSWORD);
        try {
            DatabasePasswordValidator validator = validator("prod");
            assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void rejectsPlaceholderPasswordInStaging() {
        System.setProperty("DB_PASSWORD", PLACEHOLDER_PASSWORD);
        try {
            DatabasePasswordValidator validator = validator("staging");
            assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void allowsPlaceholderPasswordInDevelopmentWithWarning() {
        System.setProperty("DB_PASSWORD", PLACEHOLDER_PASSWORD);
        try {
            DatabasePasswordValidator validator = validator("dev");
            assertThatCode(validator::validate).doesNotThrowAnyException();
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void rejectsLowDiversityPassword() {
        System.setProperty("DB_PASSWORD", LOW_DIVERSITY_PASSWORD);
        try {
            DatabasePasswordValidator validator = validator("prod");
            assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void rejectsTwoClassPasswordInProduction() {
        System.setProperty("DB_PASSWORD", TWO_CLASS_PASSWORD);
        try {
            DatabasePasswordValidator validator = validator("prod");
            assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void rejectsThreeClassNoSpecialInProduction() {
        System.setProperty("DB_PASSWORD", THREE_CLASS_NO_SPECIAL);
        try {
            DatabasePasswordValidator validator = validator("prod");
            assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void acceptsStrongPasswordInProduction() {
        System.setProperty("DB_PASSWORD", STRONG_PASSWORD);
        try {
            DatabasePasswordValidator validator = validator("prod");
            assertThatCode(validator::validate).doesNotThrowAnyException();
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void acceptsStrongPasswordInDevelopment() {
        System.setProperty("DB_PASSWORD", STRONG_PASSWORD);
        try {
            DatabasePasswordValidator validator = validator("dev");
            assertThatCode(validator::validate).doesNotThrowAnyException();
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void rejectsMissingWhenProdAndDevBothActive() {
        System.clearProperty("DB_PASSWORD");
        try {
            // Both prod and dev active - protected should win
            DatabasePasswordValidator validator = validator("prod", "dev");
            assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    @Test
    void rejectsMissingWhenStagingAndTestBothActive() {
        System.clearProperty("DB_PASSWORD");
        try {
            // Both staging and test active - protected should win
            DatabasePasswordValidator validator = validator("staging", "test");
            assertThatThrownBy(validator::validate).isInstanceOf(IllegalStateException.class);
        } finally {
            System.clearProperty("DB_PASSWORD");
        }
    }

    private static DatabasePasswordValidator validator(String... activeProfiles) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(activeProfiles);
        return new DatabasePasswordValidator(environment);
    }
}