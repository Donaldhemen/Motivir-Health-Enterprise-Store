package com.motivir.store.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class AdminSeedRunnerTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void createsBcryptAdminWhenNoneExistsAndNeverLogsPassword() {
        Logger logger = (Logger) LoggerFactory.getLogger(AdminSeedRunner.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            String rawPassword = "SuperSecretAdminPassword!";
            AppProperties props = new AppProperties(
                    new AppProperties.CorsProperties("http://localhost:5173"),
                    new AppProperties.AdminProperties("Admin@MotivirHealth.com", rawPassword));
            when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'", Integer.class))
                    .thenReturn(0);

            new AdminSeedRunner(props, jdbcTemplate, passwordEncoder)
                    .run(new DefaultApplicationArguments());

            org.mockito.ArgumentCaptor<String> hashCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
            verify(jdbcTemplate).update(
                    anyString(),
                    eq("Motivir Admin"),
                    eq("admin@motivirhealth.com"),
                    hashCaptor.capture());

            assertThat(passwordEncoder.matches(rawPassword, hashCaptor.getValue())).isTrue();
            assertThat(appender.list)
                    .noneMatch(event -> event.getFormattedMessage().contains(rawPassword));
        } finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    void skipsAdminSeedWhenAdminAlreadyExists() {
        AppProperties props = new AppProperties(
                null,
                new AppProperties.AdminProperties("admin@motivirhealth.com", "secret"));
        when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'", Integer.class))
                .thenReturn(1);

        new AdminSeedRunner(props, jdbcTemplate, passwordEncoder)
                .run(new DefaultApplicationArguments());

        verify(jdbcTemplate, never()).update(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void logsWarningAndSkipsWhenEnvVariablesMissing() {
        Logger logger = (Logger) LoggerFactory.getLogger(AdminSeedRunner.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            AppProperties props = new AppProperties(null, new AppProperties.AdminProperties("", ""));
            new AdminSeedRunner(props, jdbcTemplate, passwordEncoder)
                    .run(new DefaultApplicationArguments());

            verify(jdbcTemplate, never()).queryForObject(anyString(), eq(Integer.class));
            assertThat(appender.list)
                    .anyMatch(event -> event.getLevel() == Level.WARN);
        } finally {
            logger.detachAppender(appender);
        }
    }
}

