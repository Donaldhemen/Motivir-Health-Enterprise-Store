package com.motivir.store.security;

import com.motivir.store.common.error.ApiException;
import com.motivir.store.common.error.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * In-memory login attempt limiter keyed by normalized email.
 *
 * <p>Allows at most {@value #MAX_ATTEMPTS} attempts within a rolling {@link #WINDOW}. The attempt
 * check and the attempt record happen in one synchronized operation so concurrent requests cannot
 * exceed the limit. At most {@value #DEFAULT_MAX_ENTRIES} keys are retained; the least recently
 * used key is evicted when the cap is reached, so attacker-supplied email addresses cannot grow
 * memory without bound.
 *
 * <p>This is a single-JVM limiter, not distributed rate limiting. With more than one application
 * instance a shared store (for example Redis) would be required to enforce a global limit.
 */
@Component
public class LoginRateLimiter {

    static final int MAX_ATTEMPTS = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);
    static final int DEFAULT_MAX_ENTRIES = 10_000;

    private final Clock clock;
    private final int maxEntries;
    private final Map<String, Deque<Instant>> attempts;

    public LoginRateLimiter() {
        this(Clock.systemUTC(), DEFAULT_MAX_ENTRIES);
    }

    LoginRateLimiter(Clock clock, int maxEntries) {
        if (maxEntries < 1) {
            throw new IllegalArgumentException("maxEntries must be positive");
        }
        this.clock = clock;
        this.maxEntries = maxEntries;
        this.attempts = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Deque<Instant>> eldest) {
                return size() > LoginRateLimiter.this.maxEntries;
            }
        };
    }

    /**
     * Atomically checks the rolling window for {@code key} and records this attempt when it is
     * allowed.
     *
     * @throws ApiException with HTTP 429 and {@link ErrorCode#RATE_LIMITED} when the key already has
     *     the maximum number of attempts in the window.
     */
    public synchronized void registerAttempt(String key) {
        Instant now = clock.instant();
        Deque<Instant> timestamps = attempts.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        prune(timestamps, now);
        if (timestamps.size() >= MAX_ATTEMPTS) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    ErrorCode.RATE_LIMITED,
                    "Too many login attempts. Please try again later.");
        }
        timestamps.addLast(now);
    }

    /** Clears the recorded attempts for a key, for example after a successful login. */
    public synchronized void reset(String key) {
        attempts.remove(key);
    }

    public int maxAttempts() {
        return MAX_ATTEMPTS;
    }

    public Duration window() {
        return WINDOW;
    }

    synchronized int storedKeys() {
        return attempts.size();
    }

    private void prune(Deque<Instant> timestamps, Instant now) {
        Instant cutoff = now.minus(WINDOW);
        while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
            timestamps.pollFirst();
        }
    }
}
