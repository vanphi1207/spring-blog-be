package me.ihqqq.spring_blog.service;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import me.ihqqq.spring_blog.entity.PasswordResetToken;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.util.AfterCommit;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.ratelimit.RateLimiter;
import me.ihqqq.spring_blog.repository.EmailVerificationTokenRepository;
import me.ihqqq.spring_blog.repository.PasswordResetTokenRepository;
import me.ihqqq.spring_blog.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Slf4j
public class PasswordResetService {

    // Link đặt lại mật khẩu nhạy cảm hơn link xác thực email nên cho hiệu lực ngắn
    static long TOKEN_EXPIRY_MINUTES = 30;

    PasswordResetTokenRepository passwordResetTokenRepository;
    EmailVerificationTokenRepository emailVerificationTokenRepository;
    UserRepository userRepository;
    PasswordEncoder passwordEncoder;
    EmailService emailService;
    RateLimiter rateLimiter;
    SecureRandom secureRandom = new SecureRandom();

    /**
     * Bước 1: user nhập email, hệ thống gửi link đặt lại mật khẩu.
     * Luôn trả về bình thường dù email có tồn tại hay không để không lộ email nào đã đăng ký.
     */
    @Transactional
    public void requestReset(String email) {
        String trimmedEmail = email.trim();

        // Giới hạn theo từng email (ngoài giới hạn theo IP ở RateLimitInterceptor) để không bị
        // dùng làm công cụ spam hộp thư của người khác. Vượt giới hạn vẫn phản hồi như bình thường.
        if (rateLimiter.tryAcquire("forgot-password:" + trimmedEmail.toLowerCase(), 3, Duration.ofHours(1)) > 0) {
            log.warn("Password reset request throttled for an email");
            return;
        }

        userRepository.findByEmail(trimmedEmail).ifPresentOrElse(
                this::issueToken,
                () -> log.info("Password reset requested for an unknown email"));
    }

    /**
     * Bước 2: user mở link trong email và nhập mật khẩu mới.
     */
    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        PasswordResetToken token = passwordResetTokenRepository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_RESET_TOKEN));

        // Token hết hạn thì để job dọn dẹp xóa (xóa ở đây vô ích vì ném lỗi sẽ rollback transaction)
        if (token.isExpired()) {
            throw new AppException(ErrorCode.INVALID_RESET_TOKEN);
        }

        // Dùng một lần: xóa nguyên tử. Nếu một request khác đã dùng token này trước thì xóa được 0 dòng
        if (passwordResetTokenRepository.deleteTokenById(token.getId()) == 0) {
            throw new AppException(ErrorCode.INVALID_RESET_TOKEN);
        }

        User user = token.getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        // Mọi token phát hành trước thời điểm này (kể cả refresh token) bị từ chối: đá các phiên cũ ra
        user.setPasswordChangedAt(LocalDateTime.now());
        // Người dùng đã chứng minh quyền sở hữu email bằng cách mở link nên coi như email đã xác thực
        user.setEmailVerified(true);
        userRepository.save(user);

        // Link xác thực email cũ (nếu còn) không còn ý nghĩa
        emailVerificationTokenRepository.deleteByUserId(user.getId());

        // Báo cho chủ tài khoản biết, phòng trường hợp người khác đã đặt lại mật khẩu
        AfterCommit.run(() -> emailService.sendPasswordChangedEmail(user.getEmail(), user.getUsername()));

        log.info("Password reset completed for user: {}", user.getUsername());
    }

    /** Xóa các token đã hết hạn (dùng cho scheduled job). */
    @Transactional
    public void cleanupExpiredTokens() {
        passwordResetTokenRepository.deleteAllExpired(LocalDateTime.now());
        log.info("Expired password reset tokens deleted");
    }

    private void issueToken(User user) {
        // Mỗi user chỉ có một token hiệu lực: yêu cầu mới làm link cũ vô hiệu
        passwordResetTokenRepository.deleteByUserId(user.getId());

        String rawToken = generateRawToken();
        passwordResetTokenRepository.save(PasswordResetToken.builder()
                .tokenHash(hash(rawToken))
                .user(user)
                .expiresAt(LocalDateTime.now().plusMinutes(TOKEN_EXPIRY_MINUTES))
                .build());

        AfterCommit.run(() -> emailService.sendPasswordResetEmail(user.getEmail(), user.getUsername(), rawToken));
        log.info("Password reset email requested for user: {}", user.getUsername());
    }

    // 32 byte ngẫu nhiên từ SecureRandom (256 bit), mã hóa base64 an toàn cho URL
    private String generateRawToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}