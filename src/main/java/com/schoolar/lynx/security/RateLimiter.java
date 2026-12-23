package com.schoolar.lynx.security;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limitador em memória por janela fixa. Suficiente enquanto o backend roda em uma única instância.
 */
@Component
public class RateLimiter {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Window(Instant start, Duration length, int count) {
        Instant end() {
            return start.plus(length);
        }
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiter() {
        this(Clock.systemUTC());
    }

    RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /**
     * Registra uma chamada para a chave.
     *
     * @return 0 se a chamada foi permitida; caso contrário, os segundos até a janela liberar.
     */
    public long tryAcquire(String key, int limit, Duration window) {
        Instant now = clock.instant();
        cleanupIfNeeded(now);

        Window updated = windows.compute(key, (k, current) -> {
            if (current == null || !now.isBefore(current.end())) {
                return new Window(now, window, 1);
            }
            return new Window(current.start(), current.length(), current.count() + 1);
        });

        if (updated.count() <= limit) {
            return 0;
        }
        long seconds = Duration.between(now, updated.end()).toSeconds();
        return Math.max(1, seconds);
    }

    private void cleanupIfNeeded(Instant now) {
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(w -> !now.isBefore(w.end()));
        }
    }
}
