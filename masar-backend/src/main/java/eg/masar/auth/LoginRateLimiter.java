package eg.masar.auth;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginRateLimiter {

    private static final int MAX_ATTEMPTS = 5;
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final ConcurrentHashMap<String, Deque<Instant>> buckets = new ConcurrentHashMap<>();

    public boolean tryAcquire(String ip) {
        if (ip == null || ip.isBlank()) return true;
        var now = Instant.now();
        var cutoff = now.minus(WINDOW);
        var bucket = buckets.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (bucket) {
            while (!bucket.isEmpty() && bucket.peekFirst().isBefore(cutoff)) bucket.pollFirst();
            if (bucket.size() >= MAX_ATTEMPTS) return false;
            bucket.addLast(now);
            return true;
        }
    }
}
