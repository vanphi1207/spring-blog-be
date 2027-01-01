package me.ihqqq.spring_blog.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.exception.ErrorCode;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.time.Duration;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitInterceptor implements HandlerInterceptor {

    private record Rule(String name, String method, String path,
                        int maxRequests, Duration window, boolean perUser) {}

    private static final List<Rule> RULES = List.of(
            new Rule("login", "POST", "/auth/token", 10, Duration.ofMinutes(1), false),
            new Rule("refresh", "POST", "/auth/refresh", 30, Duration.ofMinutes(1), false),
            new Rule("register", "POST", "/users", 5, Duration.ofHours(1), false),
            new Rule("resend-verification", "POST", "/auth/resend-verification", 5, Duration.ofMinutes(10), false),
            // Quên mật khẩu: chống spam email và dò token
            new Rule("forgot-password", "POST", "/auth/forgot-password", 5, Duration.ofMinutes(10), false),
            new Rule("reset-password", "POST", "/auth/reset-password", 10, Duration.ofMinutes(10), false),
            // Đổi mật khẩu khi đã đăng nhập: chặn dò mật khẩu hiện tại bằng token bị đánh cắp
            new Rule("change-password", "PUT", "/users/my-password", 5, Duration.ofMinutes(10), true),
            new Rule("avatar-signature", "GET", "/users/my-profile/avatar/signature", 20, Duration.ofHours(1), true),
            new Rule("thumbnail-signature", "GET", "/posts/thumbnail/signature", 30, Duration.ofHours(1), true)
    );

    public static final String[] PATHS = RULES.stream().map(Rule::path).distinct().toArray(String[]::new);

    private final RateLimiter rateLimiter;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Object path = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);

        for (Rule rule : RULES) {
            if (rule.method().equalsIgnoreCase(request.getMethod()) && rule.path().equals(path)) {
                String key = rule.name() + ":" + identify(request, rule.perUser());
                long retryAfter = rateLimiter.tryAcquire(key, rule.maxRequests(), rule.window());

                if (retryAfter > 0) {
                    log.warn("Rate limit exceeded: {}", key);
                    response.setHeader("Retry-After", String.valueOf(retryAfter));
                    throw new AppException(ErrorCode.TOO_MANY_REQUESTS);
                }
                break;
            }
        }
        return true;
    }

    private String identify(HttpServletRequest request, boolean perUser) {
        if (perUser) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
                return "user:" + auth.getName();
            }
        }
        return "ip:" + request.getRemoteAddr();
    }
}