package eg.masar.common;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/** Allows each key a number of calls within a sliding window. Kept in memory, so a restart clears it. */
public class RateLimiter {

    private final int maxCalls;
    private final Duration window;
    private final ConcurrentHashMap<String, Deque<Instant>> buckets = new ConcurrentHashMap<>();

    public RateLimiter(int maxCalls, Duration window) {
        this.maxCalls = maxCalls;
        this.window = window;
    }

    public boolean tryAcquire(String key) {
        if (key == null || key.isBlank()) return true;
        var now = Instant.now();
        var cutoff = now.minus(window);
        var bucket = buckets.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (bucket) {
            while (!bucket.isEmpty() && bucket.peekFirst().isBefore(cutoff)) bucket.pollFirst();
            if (bucket.size() >= maxCalls) return false;
            bucket.addLast(now);
            return true;
        }
    }
}
