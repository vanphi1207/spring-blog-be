package me.ihqqq.spring_blog.ratelimit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimiter {

    private static final int MAX_KEYS = 100_000;

    private record Window(long resetAtMillis, int count) {}

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    @Value("${rate-limit.enabled:true}")
    private boolean enabled;

    public long tryAcquire(String key, int maxRequests, Duration window) {
        if (!enabled) {
            return 0;
        }

        long now = System.currentTimeMillis();
        if (windows.size() >= MAX_KEYS) {
            purgeExpired(now);
        }

        long[] retryAfterSeconds = {0};
        windows.compute(key, (k, current) -> {
            if (current == null || current.resetAtMillis() <= now) {
                return new Window(now + window.toMillis(), 1);
            }
            if (current.count() >= maxRequests) {
                retryAfterSeconds[0] = Math.max(1, (current.resetAtMillis() - now + 999) / 1000);
                return current;
            }
            return new Window(current.resetAtMillis(), current.count() + 1);
        });
        return retryAfterSeconds[0];
    }

    @Scheduled(fixedDelay = 300_000)
    public void purgeExpired() {
        purgeExpired(System.currentTimeMillis());
    }

    private void purgeExpired(long now) {
        windows.entrySet().removeIf(e -> e.getValue().resetAtMillis() <= now);
    }
}