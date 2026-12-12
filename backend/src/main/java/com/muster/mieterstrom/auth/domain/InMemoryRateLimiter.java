package com.muster.mieterstrom.auth.domain;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryRateLimiter {

    public record Decision(boolean allowed, long retryAfterSeconds) {}

    private final Clock clock;
    private final Map<String, Deque<Instant>> buckets = new ConcurrentHashMap<>();

    public InMemoryRateLimiter(Clock clock) {
        this.clock = clock;
    }

    public Decision tryAcquire(String key, int maxRequests, Duration window) {
        Instant now = clock.instant();
        Instant cutoff = now.minus(window);
        Deque<Instant> timestamps = buckets.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                Instant oldest = timestamps.peekFirst();
                long retrySeconds =
                        Math.max(1L, Duration.between(now, oldest.plus(window)).toSeconds() + 1L);
                return new Decision(false, retrySeconds);
            }
            timestamps.addLast(now);
            return new Decision(true, 0L);
        }
    }

    public void clear() {
        buckets.clear();
    }
}
