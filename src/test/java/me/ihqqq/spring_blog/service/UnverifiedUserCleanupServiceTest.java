package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.entity.User;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UnverifiedUserCleanupServiceTest {

    @Mock UserRepository userRepository;
    @Mock EmailVerificationTokenRepository emailVerificationTokenRepository;
    @Mock PasswordResetTokenRepository passwordResetTokenRepository;
    @InjectMocks UnverifiedUserCleanupService service;

    @Test
    void deletesTokensBeforeUsers() {
        ReflectionTestUtils.setField(service, "unverifiedTtl", Duration.ofDays(7));
        User user = User.builder().build();
        user.setId("u1");
        when(userRepository.findStaleUnverified(any())).thenReturn(List.of(user));

        assertEquals(1, service.deleteStaleUnverifiedUsers());

        InOrder order = inOrder(emailVerificationTokenRepository, passwordResetTokenRepository, userRepository);
        order.verify(emailVerificationTokenRepository).deleteByUserId("u1");
        order.verify(passwordResetTokenRepository).deleteByUserId("u1");
        order.verify(userRepository).deleteAll(List.of(user));
    }

    @Test
    void usesConfiguredTtlAsCutoff() {
        ReflectionTestUtils.setField(service, "unverifiedTtl", Duration.ofDays(3));
        when(userRepository.findStaleUnverified(any())).thenReturn(List.of());

        LocalDateTime before = LocalDateTime.now().minusDays(3);
        service.deleteStaleUnverifiedUsers();
        LocalDateTime after = LocalDateTime.now().minusDays(3);

        ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(userRepository).findStaleUnverified(cutoff.capture());
        assertFalse(cutoff.getValue().isBefore(before));
        assertFalse(cutoff.getValue().isAfter(after));
    }
}