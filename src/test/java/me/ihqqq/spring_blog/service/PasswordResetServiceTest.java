package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.entity.PasswordResetToken;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.ratelimit.RateLimiter;
import me.ihqqq.spring_blog.repository.EmailVerificationTokenRepository;
import me.ihqqq.spring_blog.repository.PasswordResetTokenRepository;
import me.ihqqq.spring_blog.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

import static me.ihqqq.spring_blog.support.ErrorAssertions.errorCodeOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock EmailVerificationTokenRepository emailVerificationTokenRepository;
    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock EmailService emailService;
    @Mock RateLimiter rateLimiter;

    @InjectMocks PasswordResetService service;

    private static User alice() {
        User user = new User();
        user.setId("u1");
        user.setUsername("alice");
        user.setEmail("alice@example.com");
        user.setPassword("old-hash");
        user.setEmailVerified(false);
        return user;
    }

    private static PasswordResetToken tokenFor(User user, String rawToken, LocalDateTime expiresAt) {
        return PasswordResetToken.builder()
                .id("t1")
                .tokenHash(PasswordResetService.hash(rawToken))
                .user(user)
                .expiresAt(expiresAt)
                .build();
    }

    // ------------------------------------------------------------ yêu cầu đặt lại

    @Test
    void unknownEmailSendsNothingAndStoresNothing() {
        when(userRepository.findByEmail("ghost@example.com")).thenReturn(Optional.empty());

        service.requestReset("ghost@example.com");

        verifyNoInteractions(emailService);
        verify(passwordResetTokenRepository, never()).save(any());
    }

    @Test
    void knownEmailStoresOnlyTheHashAndEmailsTheRawToken() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice()));

        service.requestReset("alice@example.com");

        ArgumentCaptor<PasswordResetToken> saved = ArgumentCaptor.forClass(PasswordResetToken.class);
        ArgumentCaptor<String> rawToken = ArgumentCaptor.forClass(String.class);
        InOrder order = inOrder(passwordResetTokenRepository, emailService);
        // token cũ phải bị xóa trước khi lưu token mới (mỗi user chỉ một token hiệu lực)
        order.verify(passwordResetTokenRepository).deleteByUserId("u1");
        order.verify(passwordResetTokenRepository).save(saved.capture());
        order.verify(emailService).sendPasswordResetEmail(eq("alice@example.com"), eq("alice"), rawToken.capture());

        // Trong DB là SHA-256 của token, không phải chính token gửi qua email
        assertThat(saved.getValue().getTokenHash())
                .isEqualTo(PasswordResetService.hash(rawToken.getValue()))
                .isNotEqualTo(rawToken.getValue())
                .hasSize(64);
        // 32 byte base64url không padding = 43 ký tự
        assertThat(rawToken.getValue()).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(saved.getValue().getExpiresAt())
                .isBetween(LocalDateTime.now().plusMinutes(29), LocalDateTime.now().plusMinutes(31));
    }

    @Test
    void everyRequestGetsADifferentToken() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(alice()));

        service.requestReset("alice@example.com");
        service.requestReset("alice@example.com");

        ArgumentCaptor<String> tokens = ArgumentCaptor.forClass(String.class);
        verify(emailService, org.mockito.Mockito.times(2))
                .sendPasswordResetEmail(anyString(), anyString(), tokens.capture());
        assertThat(tokens.getAllValues().get(0)).isNotEqualTo(tokens.getAllValues().get(1));
    }

    @Test
    void throttledRequestsAreIgnoredSilently() {
        when(rateLimiter.tryAcquire("forgot-password:alice@example.com", 3, Duration.ofHours(1)))
                .thenReturn(60L);

        // email viết hoa và thừa khoảng trắng vẫn tính chung một bộ đếm
        service.requestReset("  Alice@Example.com ");

        verifyNoInteractions(userRepository, emailService, passwordResetTokenRepository);
    }

    // ------------------------------------------------------------ đặt lại mật khẩu

    @Test
    void validTokenChangesThePasswordAndConsumesTheToken() {
        User user = alice();
        when(passwordResetTokenRepository.findByTokenHash(PasswordResetService.hash("raw-token")))
                .thenReturn(Optional.of(tokenFor(user, "raw-token", LocalDateTime.now().plusMinutes(10))));
        when(passwordResetTokenRepository.deleteTokenById("t1")).thenReturn(1);
        when(passwordEncoder.encode("NewPass#123")).thenReturn("new-hash");

        service.resetPassword("raw-token", "NewPass#123");

        assertThat(user.getPassword()).isEqualTo("new-hash");
        // mở được link trong email nghĩa là chủ email
        assertThat(user.isEmailVerified()).isTrue();
        // mốc đổi mật khẩu được ghi lại để vô hiệu hóa các phiên đăng nhập cũ
        assertThat(user.getPasswordChangedAt())
                .isBetween(LocalDateTime.now().minusSeconds(10), LocalDateTime.now().plusSeconds(10));
        verify(userRepository).save(user);
        verify(emailVerificationTokenRepository).deleteByUserId("u1");
        verify(emailService).sendPasswordChangedEmail("alice@example.com", "alice");
    }

    @Test
    void unknownTokenIsRejected() {
        when(passwordResetTokenRepository.findByTokenHash(PasswordResetService.hash("nope")))
                .thenReturn(Optional.empty());

        assertThat(errorCodeOf(() -> service.resetPassword("nope", "NewPass#123")))
                .isEqualTo(ErrorCode.INVALID_RESET_TOKEN);

        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder, emailService);
    }

    @Test
    void expiredTokenIsRejectedWithoutChangingAnything() {
        User user = alice();
        when(passwordResetTokenRepository.findByTokenHash(PasswordResetService.hash("old-token")))
                .thenReturn(Optional.of(tokenFor(user, "old-token", LocalDateTime.now().minusMinutes(1))));

        assertThat(errorCodeOf(() -> service.resetPassword("old-token", "NewPass#123")))
                .isEqualTo(ErrorCode.INVALID_RESET_TOKEN);

        assertThat(user.getPassword()).isEqualTo("old-hash");
        verify(passwordResetTokenRepository, never()).deleteTokenById(anyString());
        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder, emailService);
    }

    @Test
    void tokenAlreadyUsedByAConcurrentRequestIsRejected() {
        User user = alice();
        when(passwordResetTokenRepository.findByTokenHash(PasswordResetService.hash("raw-token")))
                .thenReturn(Optional.of(tokenFor(user, "raw-token", LocalDateTime.now().plusMinutes(10))));
        // một request khác đã xóa token trước: xóa được 0 dòng
        when(passwordResetTokenRepository.deleteTokenById("t1")).thenReturn(0);

        assertThat(errorCodeOf(() -> service.resetPassword("raw-token", "NewPass#123")))
                .isEqualTo(ErrorCode.INVALID_RESET_TOKEN);

        assertThat(user.getPassword()).isEqualTo("old-hash");
        verify(userRepository, never()).save(any());
        verifyNoInteractions(passwordEncoder, emailService);
    }
}