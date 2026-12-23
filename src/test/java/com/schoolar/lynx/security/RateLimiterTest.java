package com.schoolar.lynx.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class RateLimiterTest {

    private static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final MutableClock clock = new MutableClock();
    private final RateLimiter rateLimiter = new RateLimiter(clock);

    @Test
    void shouldAllowUpToLimitAndRejectNextCall() {
        for (int i = 0; i < 3; i++) {
            assertEquals(0, rateLimiter.tryAcquire("key", 3, Duration.ofMinutes(1)));
        }

        long retryAfter = rateLimiter.tryAcquire("key", 3, Duration.ofMinutes(1));

        assertTrue(retryAfter > 0);
        assertTrue(retryAfter <= 60);
    }

    @Test
    void shouldReleaseAfterWindowExpires() {
        rateLimiter.tryAcquire("key", 1, Duration.ofMinutes(1));
        assertTrue(rateLimiter.tryAcquire("key", 1, Duration.ofMinutes(1)) > 0);

        clock.advance(Duration.ofMinutes(1));

        assertEquals(0, rateLimiter.tryAcquire("key", 1, Duration.ofMinutes(1)));
    }

    @Test
    void shouldKeepKeysIndependent() {
        rateLimiter.tryAcquire("a", 1, Duration.ofMinutes(1));

        assertTrue(rateLimiter.tryAcquire("a", 1, Duration.ofMinutes(1)) > 0);
        assertEquals(0, rateLimiter.tryAcquire("b", 1, Duration.ofMinutes(1)));
    }
}
