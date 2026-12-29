package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.dto.request.ChangePasswordRequest;
import me.ihqqq.spring_blog.dto.request.UserUpdateRequest;
import me.ihqqq.spring_blog.dto.response.AuthenticationResponse;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.repository.PasswordResetTokenRepository;
import me.ihqqq.spring_blog.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static me.ihqqq.spring_blog.support.ErrorAssertions.errorCodeOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceChangePasswordTest {

    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock EmailService emailService;
    @Mock AuthenticationService authenticationService;
    @Mock PasswordResetTokenRepository passwordResetTokenRepository;

    @InjectMocks UserService userService;

    private User alice;

    @BeforeEach
    void loginAsAlice() {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken("alice", "n/a"));

        alice = new User();
        alice.setId("u1");
        alice.setUsername("alice");
        alice.setEmail("alice@example.com");
        alice.setPassword("old-hash");
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static ChangePasswordRequest request(String current, String next) {
        return ChangePasswordRequest.builder().currentPassword(current).newPassword(next).build();
    }

    @Test
    void changesThePasswordInvalidatesOldSessionsAndReturnsAFreshToken() throws Exception {
        AuthenticationResponse fresh = AuthenticationResponse.builder().token("new-token").authenticated(true).build();
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        when(passwordEncoder.matches("OldPass#1", "old-hash")).thenReturn(true);
        when(passwordEncoder.encode("NewPass#123")).thenReturn("new-hash");
        when(authenticationService.issueToken(alice)).thenReturn(fresh);

        AuthenticationResponse response = userService.changeMyPassword(request("OldPass#1", "NewPass#123"));

        assertThat(response.getToken()).isEqualTo("new-token");
        assertThat(alice.getPassword()).isEqualTo("new-hash");
        // mốc này làm mọi token cũ bị từ chối
        assertThat(alice.getPasswordChangedAt())
                .isBetween(LocalDateTime.now().minusSeconds(10), LocalDateTime.now().plusSeconds(10));
        verify(emailService).sendPasswordChangedEmail("alice@example.com", "alice");
        verify(passwordResetTokenRepository).deleteByUserId("u1");

        // phải lưu mật khẩu mới trước rồi mới cấp token mới
        InOrder order = inOrder(userRepository, authenticationService);
        order.verify(userRepository).save(alice);
        order.verify(authenticationService).issueToken(alice);
    }

    @Test
    void wrongCurrentPasswordChangesNothing() throws Exception {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        when(passwordEncoder.matches("wrong", "old-hash")).thenReturn(false);

        assertThat(errorCodeOf(() -> userService.changeMyPassword(request("wrong", "NewPass#123"))))
                .isEqualTo(ErrorCode.INVALID_CURRENT_PASSWORD);

        assertThat(alice.getPassword()).isEqualTo("old-hash");
        assertThat(alice.getPasswordChangedAt()).isNull();
        verify(userRepository, never()).save(any());
        verify(passwordEncoder, never()).encode(anyString());
        verifyNoInteractions(authenticationService, emailService, passwordResetTokenRepository);
    }

    @Test
    void profileUpdateNoLongerAcceptsPasswordFields() {
        var withPassword = UserUpdateRequest.builder().password("NewPass#123").currentPassword("OldPass#1").build();

        assertThat(errorCodeOf(() -> userService.updateUser("u1", withPassword)))
                .isEqualTo(ErrorCode.USE_CHANGE_PASSWORD_ENDPOINT);

        verifyNoInteractions(userRepository, passwordEncoder, authenticationService);
    }
}