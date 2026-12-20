package me.ihqqq.spring_blog.ratelimit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterTest {

    private RateLimiter limiter;

    @BeforeEach
    void setUp() {
        limiter = new RateLimiter();
        ReflectionTestUtils.setField(limiter, "enabled", true);
    }

    @Test
    void allowsUpToMaxThenBlocks() {
        Duration window = Duration.ofMinutes(1);

        for (int i = 0; i < 3; i++) {
            assertThat(limiter.tryAcquire("login:ip:1.1.1.1", 3, window)).isZero();
        }

        long retryAfter = limiter.tryAcquire("login:ip:1.1.1.1", 3, window);
        assertThat(retryAfter).isBetween(1L, 60L);
    }

    @Test
    void keysAreIndependent() {
        Duration window = Duration.ofMinutes(1);
        limiter.tryAcquire("login:ip:1.1.1.1", 1, window);

        assertThat(limiter.tryAcquire("login:ip:1.1.1.1", 1, window)).isPositive();
        assertThat(limiter.tryAcquire("login:ip:2.2.2.2", 1, window)).isZero();
    }

    @Test
    void allowsAgainAfterWindowExpires() throws InterruptedException {
        Duration window = Duration.ofMillis(100);
        limiter.tryAcquire("k", 1, window);
        assertThat(limiter.tryAcquire("k", 1, window)).isPositive();

        Thread.sleep(200);

        assertThat(limiter.tryAcquire("k", 1, window)).isZero();
    }

    @Test
    void blockedCallsDoNotExtendTheWindow() {
        Duration window = Duration.ofMinutes(1);
        limiter.tryAcquire("k", 1, window);

        long first = limiter.tryAcquire("k", 1, window);
        long second = limiter.tryAcquire("k", 1, window);

        // Thời gian chờ chỉ giảm (hoặc bằng) chứ không bị gia hạn thêm sau mỗi lần bị chặn
        assertThat(second).isLessThanOrEqualTo(first);
    }

    @Test
    void disabledLimiterNeverBlocks() {
        ReflectionTestUtils.setField(limiter, "enabled", false);

        for (int i = 0; i < 100; i++) {
            assertThat(limiter.tryAcquire("k", 1, Duration.ofMinutes(1))).isZero();
        }
    }
}