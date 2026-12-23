package com.schoolar.lynx.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class LoginAttemptServiceTest {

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
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final MutableClock clock = new MutableClock();
    private final LoginAttemptService service = new LoginAttemptService(clock);

    private void fail(String email, int times) {
        for (int i = 0; i < times; i++) {
            service.recordFailure(email);
        }
    }

    @Test
    void shouldNotBlockBeforeMaxFailures() {
        fail("user@lynx.com", LoginAttemptService.MAX_FAILURES - 1);

        assertDoesNotThrow(() -> service.checkBlocked("user@lynx.com"));
    }

    @Test
    void shouldBlockAfterMaxFailures() {
        fail("user@lynx.com", LoginAttemptService.MAX_FAILURES);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.checkBlocked("user@lynx.com"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
    }

    @Test
    void shouldUnblockAfterBlockDuration() {
        fail("user@lynx.com", LoginAttemptService.MAX_FAILURES);

        clock.advance(LoginAttemptService.BLOCK_DURATION);

        assertDoesNotThrow(() -> service.checkBlocked("user@lynx.com"));
    }

    @Test
    void shouldStartNewCountAfterFailureWindow() {
        fail("user@lynx.com", LoginAttemptService.MAX_FAILURES - 1);
        clock.advance(LoginAttemptService.FAILURE_WINDOW);

        service.recordFailure("user@lynx.com");

        assertDoesNotThrow(() -> service.checkBlocked("user@lynx.com"));
    }

    @Test
    void shouldResetFailures() {
        fail("user@lynx.com", LoginAttemptService.MAX_FAILURES - 1);

        service.reset("user@lynx.com");
        service.recordFailure("user@lynx.com");

        assertDoesNotThrow(() -> service.checkBlocked("user@lynx.com"));
    }

    @Test
    void shouldNormalizeEmail() {
        fail(" User@Lynx.com ", LoginAttemptService.MAX_FAILURES);

        assertThrows(ResponseStatusException.class, () -> service.checkBlocked("user@lynx.com"));
    }
}
