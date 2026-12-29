package me.ihqqq.spring_blog.ratelimit;

import me.ihqqq.spring_blog.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RateLimitInterceptorTest {

    @RestController
    static class FakeController {
        @PostMapping("/auth/token")
        String login() {
            return "ok";
        }
    }

    private static final int LOGIN_LIMIT = 10;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        RateLimiter rateLimiter = new RateLimiter();
        ReflectionTestUtils.setField(rateLimiter, "enabled", true);

        mockMvc = MockMvcBuilders.standaloneSetup(new FakeController())
                .addMappedInterceptors(RateLimitInterceptor.PATHS, new RateLimitInterceptor(rateLimiter))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private void useUpLoginLimit() throws Exception {
        for (int i = 0; i < LOGIN_LIMIT; i++) {
            mockMvc.perform(post("/auth/token")).andExpect(status().isOk());
        }
    }

    @Test
    void blocksRequestsOverTheLimit() throws Exception {
        useUpLoginLimit();

        mockMvc.perform(post("/auth/token")).andExpect(status().isTooManyRequests());
    }

    @Test
    void encodedPathSharesTheSameLimit() throws Exception {
        useUpLoginLimit();

        mockMvc.perform(post(URI.create("/auth/%74oken"))).andExpect(status().isTooManyRequests());
    }
}