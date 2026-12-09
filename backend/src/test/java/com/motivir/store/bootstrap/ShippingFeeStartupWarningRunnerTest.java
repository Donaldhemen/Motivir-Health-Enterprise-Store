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
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;

class ShippingFeeStartupWarningRunnerTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

    @Test
    void logsWarningInProdWhenZeroShippingFeePlaceholdersExist() {
        Logger logger = (Logger) LoggerFactory.getLogger(ShippingFeeStartupWarningRunner.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);

        try {
            MockEnvironment env = new MockEnvironment().withProperty("spring.profiles.active", "prod");
            env.setActiveProfiles("prod");
            when(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM shipping_fees WHERE fee = 0.00", Integer.class))
                    .thenReturn(37);

            new ShippingFeeStartupWarningRunner(env, jdbcTemplate)
                    .run(new DefaultApplicationArguments());

            assertThat(appender.list)
                    .anyMatch(event -> event.getLevel() == Level.WARN
                            && event.getFormattedMessage().contains("37 state(s)"));
        } finally {
            logger.detachAppender(appender);
        }
    }

    @Test
    void doesNotQueryOrWarnOutsideProdProfile() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("dev");

        new ShippingFeeStartupWarningRunner(env, jdbcTemplate)
                .run(new DefaultApplicationArguments());

        verify(jdbcTemplate, never()).queryForObject(anyString(), eq(Integer.class));
    }
}

