package me.ihqqq.spring_blog.service;

import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import me.ihqqq.spring_blog.dto.request.AuthenticationRequest;
import me.ihqqq.spring_blog.dto.request.IntrospectRequest;
import me.ihqqq.spring_blog.dto.request.LogoutRequest;
import me.ihqqq.spring_blog.dto.request.RefreshRequest;
import me.ihqqq.spring_blog.entity.InvalidatedToken;
import me.ihqqq.spring_blog.entity.Role;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.repository.InvalidatedTokenRepository;
import me.ihqqq.spring_blog.repository.SessionState;
import me.ihqqq.spring_blog.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.Optional;
import java.util.Set;

import static me.ihqqq.spring_blog.support.ErrorAssertions.errorCodeOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthenticationServiceTest {

    private static final String SIGNER_KEY = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String PASSWORD = "Secret#123";

    @Mock UserRepository userRepository;
    @Mock InvalidatedTokenRepository invalidatedTokenRepository;

    PasswordEncoder passwordEncoder;
    AuthenticationService service;
    User alice;

    @BeforeEach
    void setUp() {
        passwordEncoder = spy(new BCryptPasswordEncoder(4));

        service = new AuthenticationService(userRepository, invalidatedTokenRepository, passwordEncoder);
        ReflectionTestUtils.setField(service, "signerKey", SIGNER_KEY);
        ReflectionTestUtils.setField(service, "validDuration", 3600L);
        ReflectionTestUtils.setField(service, "refreshableDuration", 36000L);
        service.initDummyPasswordHash();
        clearInvocations(passwordEncoder);

        Role role = new Role();
        role.setName("USER");

        alice = new User();
        alice.setId("u1");
        alice.setUsername("alice");
        alice.setPassword(passwordEncoder.encode(PASSWORD));
        alice.setEmailVerified(true);
        alice.setRoles(Set.of(role));
        clearInvocations(passwordEncoder);

        givenSessionState(LocalDateTime.now().minusDays(1), null, null);
    }

    private void givenSessionState(LocalDateTime createdAt, LocalDateTime passwordChangedAt,
                                   LocalDateTime rolesChangedAt) {
        when(userRepository.findSessionStateByUsername("alice"))
                .thenReturn(Optional.of(new SessionState(createdAt, passwordChangedAt, rolesChangedAt)));
    }

    private static AuthenticationRequest login(String username, String password) {
        return AuthenticationRequest.builder().username(username).password(password).build();
    }

    private static JWTClaimsSet claimsOf(String token) throws Exception {
        return SignedJWT.parse(token).getJWTClaimsSet();
    }


    @Test
    void unknownUsernameAndWrongPasswordGiveTheSameError() {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        ErrorCode unknownUser = errorCodeOf(() -> service.authenticate(login("ghost", PASSWORD)));
        ErrorCode wrongPassword = errorCodeOf(() -> service.authenticate(login("alice", "wrong")));

        assertThat(unknownUser).isEqualTo(ErrorCode.INVALID_CREDENTIALS);
        assertThat(wrongPassword).isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    }

    @Test
    void bcryptStillRunsWhenUsernameDoesNotExist() {
        errorCodeOf(() -> service.authenticate(login("ghost", PASSWORD)));

        // Chống dò username qua thời gian phản hồi: vẫn phải so sánh với hash giả
        verify(passwordEncoder).matches(eq(PASSWORD), anyString());
    }

    @Test
    void unverifiedEmailIsOnlyRevealedAfterCorrectPassword() {
        alice.setEmailVerified(false);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        assertThat(errorCodeOf(() -> service.authenticate(login("alice", "wrong"))))
                .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
        assertThat(errorCodeOf(() -> service.authenticate(login("alice", PASSWORD))))
                .isEqualTo(ErrorCode.EMAIL_NOT_VERIFIED);
    }

    @Test
    void successfulLoginReturnsSignedTokenWithScopeAndRefreshExpiry() throws Exception {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        var response = service.authenticate(login("alice", PASSWORD));

        assertThat(response.isAuthenticated()).isTrue();
        JWTClaimsSet claims = claimsOf(response.getToken());
        assertThat(claims.getSubject()).isEqualTo("alice");
        assertThat(claims.getStringClaim("scope")).isEqualTo("ROLE_USER");
        // mốc refresh phải muộn hơn mốc hết hạn của access token
        assertThat(claims.getDateClaim("refresh_exp")).isAfter(claims.getExpirationTime());
    }


    @Test
    void refreshKeepsTheOriginalRefreshDeadlineInsteadOfSlidingIt() throws Exception {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        String first = service.authenticate(login("alice", PASSWORD)).getToken();
        Date deadline = claimsOf(first).getDateClaim("refresh_exp");

        Thread.sleep(1100); // đủ để iat của token mới khác iat của token cũ (độ phân giải giây)
        String second = service.refreshToken(RefreshRequest.builder().token(first).build()).getToken();
        String third = service.refreshToken(RefreshRequest.builder().token(second).build()).getToken();

        assertThat(claimsOf(second).getIssueTime()).isAfter(claimsOf(first).getIssueTime());
        assertThat(claimsOf(second).getDateClaim("refresh_exp")).isEqualTo(deadline);
        assertThat(claimsOf(third).getDateClaim("refresh_exp")).isEqualTo(deadline);
    }

    @Test
    void refreshIsRejectedOnceTheRefreshWindowHasPassed() throws Exception {
        ReflectionTestUtils.setField(service, "refreshableDuration", 1L);
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));

        String token = service.authenticate(login("alice", PASSWORD)).getToken();
        Thread.sleep(1200);

        assertThat(errorCodeOf(() -> service.refreshToken(RefreshRequest.builder().token(token).build())))
                .isEqualTo(ErrorCode.UNAUTHENTICATED);
    }

    @Test
    void refreshInvalidatesTheOldTokenUntilTheRefreshDeadline() throws Exception {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        String token = service.authenticate(login("alice", PASSWORD)).getToken();
        JWTClaimsSet claims = claimsOf(token);

        service.refreshToken(RefreshRequest.builder().token(token).build());

        ArgumentCaptor<InvalidatedToken> saved = ArgumentCaptor.forClass(InvalidatedToken.class);
        verify(invalidatedTokenRepository, atLeastOnce()).saveAndFlush(saved.capture());
        InvalidatedToken blacklisted = saved.getValue();
        assertThat(blacklisted.getId()).isEqualTo(claims.getJWTID());
        // phải lưu đến mốc refresh (không phải mốc exp của access token), nếu không token cũ refresh lại được
        assertThat(blacklisted.getExpiryTime()).isEqualTo(claims.getDateClaim("refresh_exp"));
    }

    @Test
    void refreshRejectsTokensThatWereAlreadyInvalidated() throws Exception {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        String token = service.authenticate(login("alice", PASSWORD)).getToken();
        when(invalidatedTokenRepository.existsById(claimsOf(token).getJWTID())).thenReturn(true);

        assertThat(errorCodeOf(() -> service.refreshToken(RefreshRequest.builder().token(token).build())))
                .isEqualTo(ErrorCode.UNAUTHENTICATED);
    }

    // Mô phỏng request đến sau: vẫn qua được existsById nhưng INSERT thì trùng khóa chính
    private void givenTokenWasJustInvalidatedByAnotherRequest() {
        when(invalidatedTokenRepository.saveAndFlush(any(InvalidatedToken.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key"));
    }

    @Test
    void concurrentRefreshOfTheSameTokenIsRejected() throws Exception {
        String token = loginAlice();
        givenTokenWasJustInvalidatedByAnotherRequest();

        assertThat(errorCodeOf(() -> service.refreshToken(RefreshRequest.builder().token(token).build())))
                .isEqualTo(ErrorCode.UNAUTHENTICATED);
    }

    @Test
    void concurrentLogoutOfTheSameTokenIsNotAnError() throws Exception {
        String token = loginAlice();
        givenTokenWasJustInvalidatedByAnotherRequest();

        assertThatCode(() -> service.logout(LogoutRequest.builder().token(token).build()))
                .doesNotThrowAnyException();
    }

    @Test
    void invalidatedTokenIsAlwaysInsertedNeverMerged() {
        assertThat(new InvalidatedToken().isNew()).isTrue();
    }


    @Test
    void logoutBlacklistsTheTokenUntilTheRefreshDeadline() throws Exception {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        String token = service.authenticate(login("alice", PASSWORD)).getToken();
        JWTClaimsSet claims = claimsOf(token);

        service.logout(LogoutRequest.builder().token(token).build());

        ArgumentCaptor<InvalidatedToken> saved = ArgumentCaptor.forClass(InvalidatedToken.class);
        verify(invalidatedTokenRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo(claims.getJWTID());
        assertThat(saved.getValue().getExpiryTime()).isEqualTo(claims.getDateClaim("refresh_exp"));
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() throws Exception {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        String token = service.authenticate(login("alice", PASSWORD)).getToken();

        ReflectionTestUtils.setField(service, "signerKey", "f".repeat(64));

        assertThat(errorCodeOf(() -> service.refreshToken(RefreshRequest.builder().token(token).build())))
                .isEqualTo(ErrorCode.UNAUTHENTICATED);
    }


    private static LocalDateTime issuedAtOf(String token) throws Exception {
        return LocalDateTime.ofInstant(claimsOf(token).getIssueTime().toInstant(), ZoneId.systemDefault());
    }

    private boolean isValid(String token) throws Exception {
        return service.introspect(IntrospectRequest.builder().token(token).build()).isValid();
    }

    @Test
    void tokenIssuedBeforeAPasswordChangeIsRejectedForAccessAndRefresh() throws Exception {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        String token = service.authenticate(login("alice", PASSWORD)).getToken();
        assertThat(isValid(token)).isTrue();

        // mật khẩu được đặt lại sau khi token này được phát hành
        givenSessionState(issuedAtOf(token).minusDays(1), issuedAtOf(token).plusSeconds(5), null);

        assertThat(isValid(token)).isFalse();
        assertThat(errorCodeOf(() -> service.refreshToken(RefreshRequest.builder().token(token).build())))
                .isEqualTo(ErrorCode.UNAUTHENTICATED);
    }

    @Test
    void tokenIssuedAfterTheLastPasswordChangeStillWorks() throws Exception {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        String token = service.authenticate(login("alice", PASSWORD)).getToken();
        givenSessionState(issuedAtOf(token).minusDays(1), issuedAtOf(token).minusHours(1), null);

        assertThat(isValid(token)).isTrue();
        assertThat(service.refreshToken(RefreshRequest.builder().token(token).build()).isAuthenticated()).isTrue();
    }

    @Test
    void sessionStartedInTheSameSecondAsThePasswordChangeIsNotLockedOut() throws Exception {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        String token = service.authenticate(login("alice", PASSWORD)).getToken();
        // iat chỉ chính xác đến giây: đổi mật khẩu 0,5 giây sau mốc iat vẫn là cùng một giây
        givenSessionState(issuedAtOf(token).minusDays(1), issuedAtOf(token).plusNanos(500_000_000), null);

        assertThat(isValid(token)).isTrue();
    }

    @Test
    void issueTokenCreatesAnAuthenticatedValidTokenForTheGivenUser() throws Exception {
        var response = service.issueToken(alice);

        assertThat(response.isAuthenticated()).isTrue();
        JWTClaimsSet claims = claimsOf(response.getToken());
        assertThat(claims.getSubject()).isEqualTo("alice");
        assertThat(claims.getDateClaim("refresh_exp")).isAfter(claims.getExpirationTime());
        assertThat(isValid(response.getToken())).isTrue();
    }


    private String loginAlice() throws Exception {
        when(userRepository.findByUsername("alice")).thenReturn(Optional.of(alice));
        return service.authenticate(login("alice", PASSWORD)).getToken();
    }

    @Test
    void tokenOfADeletedUserIsRejected() throws Exception {
        String token = loginAlice();
        when(userRepository.findSessionStateByUsername("alice")).thenReturn(Optional.empty());

        assertThat(isValid(token)).isFalse();
    }

    @Test
    void tokenIssuedBeforeARoleChangeIsRejected() throws Exception {
        String token = loginAlice();
        givenSessionState(issuedAtOf(token).minusDays(1), null, issuedAtOf(token).plusSeconds(5));

        assertThat(isValid(token)).isFalse();
    }

    @Test
    void oldTokenDoesNotWorkForANewAccountWithTheSameUsername() throws Exception {
        String token = loginAlice();
        givenSessionState(issuedAtOf(token).plusSeconds(5), null, null);

        assertThat(isValid(token)).isFalse();
    }

    @Test
    void introspectReportsMalformedTokensAsInvalid() throws Exception {
        assertThat(isValid(null)).isFalse();
        assertThat(isValid("")).isFalse();
        assertThat(isValid("not-a-jwt")).isFalse();
    }

    @Test
    void forgedTokenWithoutTimeClaimsIsRejectedNotCrashing() {
        // header {"alg":"HS512"}, payload {"sub":"alice"}, chữ ký giả
        String forged = "eyJhbGciOiJIUzUxMiJ9.eyJzdWIiOiJhbGljZSJ9.c2ln";

        assertThat(errorCodeOf(() -> service.refreshToken(RefreshRequest.builder().token(forged).build())))
                .isEqualTo(ErrorCode.UNAUTHENTICATED);
    }

    @Test
    void tokenWithAnUnsupportedAlgorithmIsInvalid() throws Exception {
        // header {"alg":"RS256"}
        assertThat(isValid("eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJhbGljZSJ9.c2ln")).isFalse();
    }
}