package com.motivir.store.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.motivir.store.common.error.ApiException;
import com.motivir.store.common.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class LoginRateLimiterTest {

    private final LoginRateLimiter limiter = new LoginRateLimiter();

    @Test
    void allowsExactlyMaximumAttempts() {
        assertThatCode(() -> {
                    for (int i = 0; i < limiter.maxAttempts(); i++) {
                        limiter.registerAttempt("ada@example.com");
                    }
                })
                .doesNotThrowAnyException();
    }

    @Test
    void blocksTheAttemptAfterMaximumFailuresWithinTheWindow() {
        for (int i = 0; i < limiter.maxAttempts(); i++) {
            limiter.registerAttempt("ada@example.com");
        }

        assertThatThrownBy(() -> limiter.registerAttempt("ada@example.com"))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(apiEx.getCode()).isEqualTo(ErrorCode.RATE_LIMITED);
                });
    }

    @Test
    void resetClearsFailuresForThatKey() {
        for (int i = 0; i < limiter.maxAttempts(); i++) {
            limiter.registerAttempt("ada@example.com");
        }

        limiter.reset("ada@example.com");

        assertThatCode(() -> limiter.registerAttempt("ada@example.com")).doesNotThrowAnyException();
    }

    @Test
    void limitsAreTrackedIndependentlyPerKey() {
        for (int i = 0; i < limiter.maxAttempts(); i++) {
            limiter.registerAttempt("ada@example.com");
        }

        assertThatCode(() -> limiter.registerAttempt("bola@example.com")).doesNotThrowAnyException();
    }

    @Test
    void attemptsExpireAfterTheRollingWindow() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        LoginRateLimiter windowedLimiter = new LoginRateLimiter(clock, 100);
        for (int i = 0; i < windowedLimiter.maxAttempts(); i++) {
            windowedLimiter.registerAttempt("ada@example.com");
        }

        assertThatThrownBy(() -> windowedLimiter.registerAttempt("ada@example.com"))
                .isInstanceOf(ApiException.class);

        clock.advance(LoginRateLimiter.WINDOW.plusSeconds(1));

        assertThatCode(() -> windowedLimiter.registerAttempt("ada@example.com"))
                .doesNotThrowAnyException();
    }

    @Test
    void concurrentAttemptsCannotExceedTheLimit() throws Exception {
        int threads = 25;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        limiter.registerAttempt("ada@example.com");
                        return true;
                    } catch (ApiException ex) {
                        return false;
                    }
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            int allowed = 0;
            for (Future<Boolean> result : results) {
                if (result.get(5, TimeUnit.SECONDS)) {
                    allowed++;
                }
            }

            assertThat(allowed).isEqualTo(limiter.maxAttempts());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void storedKeysRemainBoundedByTheConfiguredCapacity() {
        LoginRateLimiter boundedLimiter = new LoginRateLimiter(Clock.systemUTC(), 3);

        for (int i = 0; i < 20; i++) {
            boundedLimiter.registerAttempt("attacker" + i + "@example.com");
        }

        assertThat(boundedLimiter.storedKeys()).isLessThanOrEqualTo(3);
    }

    private static final class MutableClock extends Clock {

        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
