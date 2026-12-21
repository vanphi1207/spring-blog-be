package me.ihqqq.spring_blog.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.ihqqq.spring_blog.service.AuthenticationService;
import me.ihqqq.spring_blog.service.EmailVerificationService;
import me.ihqqq.spring_blog.service.PasswordResetService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class TokenCleanupScheduler {

    private final EmailVerificationService emailVerificationService;
    private final AuthenticationService authenticationService;
    private final PasswordResetService passwordResetService;

    /**
     * Chạy lúc 2:00 sáng mỗi ngày để xóa các token đã hết hạn
     * Cron: giây phút giờ ngày tháng thứ
     */
    @Scheduled(cron = "0 0 2 * * *")
    public void cleanupExpiredVerificationTokens() {
        log.info("Running scheduled cleanup of expired email verification tokens....");
        emailVerificationService.cleanupExpiredTokens();
    }

    /**
     * Chạy lúc 2:30 sáng mỗi ngày để xóa các token đăng nhập đã bị vô hiệu hóa (logout/refresh)
     * và không còn khả năng dùng lại
     */
    @Scheduled(cron = "0 30 2 * * *")
    public void cleanupInvalidatedTokens() {
        log.info("Running scheduled cleanup of invalidated JWT tokens....");
        authenticationService.cleanupInvalidatedTokens();
    }

    /**
     * Chạy lúc 2:15 sáng mỗi ngày để xóa các token đặt lại mật khẩu đã hết hạn
     */
    @Scheduled(cron = "0 15 2 * * *")
    public void cleanupExpiredPasswordResetTokens() {
        log.info("Running scheduled cleanup of expired password reset tokens....");
        passwordResetService.cleanupExpiredTokens();
    }

}