package me.ihqqq.spring_blog.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class RefreshCookie {

    public static final String NAME = "refresh_token";

    @Value("${server.servlet.context-path:}")
    private String contextPath;

    @Value("${jwt.refreshable-duration}")
    private long maxAgeSeconds;

    @Value("${app.auth.cookie-secure:true}")
    private boolean secure;

    @Value("${app.auth.cookie-same-site:Lax}")
    private String sameSite;

    public String create(String token) {
        return build(token, Duration.ofSeconds(maxAgeSeconds));
    }

    public String clear() {
        return build("", Duration.ZERO);
    }

    private String build(String value, Duration maxAge) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite(sameSite)
                .path(contextPath + "/auth")
                .maxAge(maxAge)
                .build()
                .toString();
    }
}
