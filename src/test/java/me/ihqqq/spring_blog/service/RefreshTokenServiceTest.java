package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.entity.RefreshToken;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static me.ihqqq.spring_blog.support.ErrorAssertions.errorCodeOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock RefreshTokenRepository repository;

    @InjectMocks RefreshTokenService service;

    private final User user = new User();

    private RefreshToken stored() {
        RefreshToken token = RefreshToken.builder()
                .id("t1").familyId("f1").user(user)
                .createdAt(LocalDateTime.now().minusHours(1))
                .expiresAt(LocalDateTime.now().plusDays(1))
                .build();
        when(repository.findByTokenHash(RefreshTokenService.hash("raw"))).thenReturn(Optional.of(token));
        return token;
    }

    private void assertRejected() {
        assertThat(errorCodeOf(() -> service.rotate("raw"))).isEqualTo(ErrorCode.UNAUTHENTICATED);
        verify(repository, never()).save(any());
    }

    @Test
    void rotationKeepsTheSessionAndItsDeadline() {
        RefreshToken current = stored();
        when(repository.markUsed(eq("t1"), any())).thenReturn(1);

        var rotation = service.rotate("raw");

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getFamilyId()).isEqualTo("f1");
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(current.getExpiresAt());
        assertThat(saved.getValue().getTokenHash())
                .isEqualTo(RefreshTokenService.hash(rotation.refreshToken()));
    }

    @Test
    void reusingATokenRevokesTheWholeSession() {
        stored().setUsedAt(LocalDateTime.now());

        assertRejected();
        verify(repository).deleteByFamilyId("f1");
    }

    @Test
    void losingAConcurrentRotationAlsoRevokesTheSession() {
        stored();
        when(repository.markUsed(eq("t1"), any())).thenReturn(0);

        assertRejected();
        verify(repository).deleteByFamilyId("f1");
    }

    @Test
    void expiredTokenIsRejected() {
        stored().setExpiresAt(LocalDateTime.now().minusSeconds(1));

        assertRejected();
    }

    @Test
    void tokenIssuedBeforeAPasswordChangeIsRejected() {
        stored();
        user.setPasswordChangedAt(LocalDateTime.now());

        assertRejected();
    }

    @Test
    void missingTokenIsRejected() {
        assertThat(errorCodeOf(() -> service.rotate(null))).isEqualTo(ErrorCode.UNAUTHENTICATED);
    }
}
