package com.schoolar.lynx.security;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bloqueia temporariamente um e-mail após falhas seguidas de login. Mantido em memória.
 */
@Service
public class LoginAttemptService {

    static final int MAX_FAILURES = 10;
    static final Duration FAILURE_WINDOW = Duration.ofMinutes(15);
    static final Duration BLOCK_DURATION = Duration.ofMinutes(15);
    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Attempts(Instant firstFailure, int failures, Instant blockedUntil) {}

    private final Map<String, Attempts> attempts = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginAttemptService() {
        this(Clock.systemUTC());
    }

    LoginAttemptService(Clock clock) {
        this.clock = clock;
    }

    public void checkBlocked(String email) {
        Attempts current = attempts.get(normalize(email));
        if (current != null && current.blockedUntil() != null
                && clock.instant().isBefore(current.blockedUntil())) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Muitas tentativas. Tente novamente mais tarde."
            );
        }
    }

    public void recordFailure(String email) {
        Instant now = clock.instant();
        cleanupIfNeeded(now);

        attempts.compute(normalize(email), (key, current) -> {
            if (current == null || isExpired(current, now)) {
                return new Attempts(now, 1, null);
            }
            int failures = current.failures() + 1;
            Instant blockedUntil = failures >= MAX_FAILURES ? now.plus(BLOCK_DURATION) : null;
            return new Attempts(current.firstFailure(), failures, blockedUntil);
        });
    }

    public void reset(String email) {
        attempts.remove(normalize(email));
    }

    private boolean isExpired(Attempts current, Instant now) {
        if (current.blockedUntil() != null) {
            return !now.isBefore(current.blockedUntil());
        }
        return !now.isBefore(current.firstFailure().plus(FAILURE_WINDOW));
    }

    private void cleanupIfNeeded(Instant now) {
        if (attempts.size() > CLEANUP_THRESHOLD) {
            attempts.values().removeIf(a -> isExpired(a, now));
        }
    }

    private String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
