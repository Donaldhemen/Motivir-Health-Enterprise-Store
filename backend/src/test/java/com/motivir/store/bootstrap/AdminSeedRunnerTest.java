package com.motivir.store.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.motivir.store.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class AdminSeedRunnerTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    // Meets new policy: 22 chars, 4 classes (upper, lower, digit, special), 15 distinct
    private static final String STRONG_PASSWORD = "SuperSecretAdminPass123!";
    // Meets new policy: 19 chars, 4 classes, 14 distinct
    private static final String STRONG_PASSWORD_2 = "StrongAdminPass123!!";

    @Test
    void createsBcryptAdminWhenNoneExistsAndNeverLogsPassword() {
        Logger logger = (Logger) LoggerFactory.getLogger(AdminSeedRunner.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            AppProperties props = new AppProperties(
                    new AppProperties.CorsProperties("http://localhost:5173"),
                    new AppProperties.AdminProperties("Admin@MotivirHealth.com", STRONG_PASSWORD));
            when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'", Integer.class))
                    .thenReturn(0);
            MockEnvironment env = new MockEnvironment();
            env.setActiveProfiles("dev");

            new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                    .run(new DefaultApplicationArguments());

            org.mockito.ArgumentCaptor<String> hashCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
            verify(jdbcTemplate).update(
                    anyString(),
                    eq("Motivir Admin"),
                    eq("admin@motivirhealth.com"),
                    hashCaptor.capture());

            assertThat(passwordEncoder.matches(STRONG_PASSWORD, hashCaptor.getValue())).isTrue();
            assertThat(appender.list)
                    .noneMatch(event -> event.getFormattedMessage().contains(STRONG_PASSWORD));
        } finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    void skipsAdminSeedWhenAdminAlreadyExists() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("admin@motivirhealth.com", STRONG_PASSWORD));
        when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'", Integer.class))
                .thenReturn(1);
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("dev");

        new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments());

        verify(jdbcTemplate, never()).update(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void logsWarningAndSkipsWhenEnvVariablesMissingInDev() {
        Logger logger = (Logger) LoggerFactory.getLogger(AdminSeedRunner.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            AppProperties props = new AppProperties(null, new AppProperties.AdminProperties("", ""));
            MockEnvironment env = new MockEnvironment();
            env.setActiveProfiles("dev");

            new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                    .run(new DefaultApplicationArguments());

            verify(jdbcTemplate, never()).queryForObject(anyString(), eq(Integer.class));
            assertThat(appender.list)
                    .anyMatch(event -> event.getLevel() == Level.WARN);
        } finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    void rejectsMissingEmailInProduction() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("", STRONG_PASSWORD));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_EMAIL and ADMIN_PASSWORD must be configured");
    }

    @Test
    void rejectsMissingPasswordInProduction() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("admin@example.com", ""));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_EMAIL and ADMIN_PASSWORD must be configured");
    }

    @Test
    void rejectsMissingBothInProduction() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("", ""));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_EMAIL and ADMIN_PASSWORD must be configured");
    }

    @Test
    void rejectsMissingEmailInStaging() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("", STRONG_PASSWORD));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("staging");

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_EMAIL and ADMIN_PASSWORD must be configured");
    }

    @Test
    void rejectsMissingPasswordInDefaultProfile() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("admin@example.com", ""));
        MockEnvironment env = new MockEnvironment();
        // No active profiles = default profile, which is protected

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_EMAIL and ADMIN_PASSWORD must be configured");
    }

    @Test
    void allowsMissingInDevelopmentWithWarning() {
        AppProperties props = new AppProperties(null, new AppProperties.AdminProperties("", ""));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("dev");

        assertThatCode(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .doesNotThrowAnyException();
    }

    @Test
    void allowsMissingInTestWithWarning() {
        AppProperties props = new AppProperties(null, new AppProperties.AdminProperties("", ""));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("test");

        assertThatCode(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsPlaceholderPasswordInProduction() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("admin@example.com", "change_me_admin_password"));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("placeholder");
    }

    @Test
    void rejectsPlaceholderPasswordInStaging() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("admin@example.com", "change_me_admin_password"));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("staging");

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("placeholder");
    }

    @Test
    void rejectsShortPasswordInProduction() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("admin@example.com", "short"));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 16");
    }

    @Test
    void rejectsLowDiversityPasswordInProduction() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("admin@example.com", "aaaaaaaaaaaaaaaa"));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("distinct characters");
    }

    @Test
    void rejectsTwoClassPasswordInProduction() {
        // 16 chars, 16 distinct (a-h, 1-8), lower + digit only = 2 classes, needs 3
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("admin@example.com", "abcdefgh12345678"));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("classes");
    }

    @Test
    void rejectsInsufficientCharacterClassesInProduction() {
        // 16 chars, 16 distinct (A-H, a-h), upper + lower only = 2 classes
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("admin@example.com", "AaBbCcDdEeFfGgHh"));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("classes");
    }

    @Test
    void allowsPlaceholderPasswordInDevelopmentWithWarning() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("admin@example.com", "change_me_admin_password"));
        when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'", Integer.class))
                .thenReturn(0);
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("dev");

        assertThatCode(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .doesNotThrowAnyException();
    }

    @Test
    void allowsStrongPasswordInProduction() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("admin@example.com", STRONG_PASSWORD_2));
        when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'", Integer.class))
                .thenReturn(0);
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod");

        assertThatCode(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsDefaultProfileWithoutExplicitDevOrTest() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("admin@example.com", "change_me_admin_password"));
        MockEnvironment env = new MockEnvironment();
        // No active profiles = default profile, which is protected

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("placeholder");
    }

    @Test
    void rejectsMissingWhenProdAndDevBothActive() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("", ""));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("prod", "dev");

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_EMAIL and ADMIN_PASSWORD must be configured");
    }

    @Test
    void rejectsMissingWhenStagingAndTestBothActive() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("", ""));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("staging", "test");

        assertThatThrownBy(() -> new AdminSeedRunner(props, jdbcTemplate, passwordEncoder, env)
                .run(new DefaultApplicationArguments()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_EMAIL and ADMIN_PASSWORD must be configured");
    }
}