package me.ihqqq.spring_blog.service;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.annotation.PostConstruct;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import me.ihqqq.spring_blog.dto.request.AuthenticationRequest;
import me.ihqqq.spring_blog.dto.request.IntrospectRequest;
import me.ihqqq.spring_blog.dto.response.AuthenticationResponse;
import me.ihqqq.spring_blog.dto.response.IntrospectResponse;
import me.ihqqq.spring_blog.entity.InvalidatedToken;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.repository.InvalidatedTokenRepository;
import me.ihqqq.spring_blog.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.text.ParseException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Objects;
import java.util.stream.Stream;
import java.util.StringJoiner;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AuthenticationService {

    UserRepository userRepository;
    InvalidatedTokenRepository invalidatedTokenRepository;
    PasswordEncoder passwordEncoder;
    RefreshTokenService refreshTokenService;

    // Hash giả để vẫn tốn thời gian BCrypt khi username không tồn tại (chống dò username qua thời gian phản hồi)
    @NonFinal
    String dummyPasswordHash;

    @NonFinal
    @Value("${jwt.signerKey}")
    protected String signerKey;

    @NonFinal
    @Value("${jwt.valid-duration}")
    protected long validDuration;


    // Dừng ngay lúc khởi động nếu khóa quá ngắn, thay vì lỗi 500 ở lần đăng nhập đầu tiên
    @PostConstruct
    void init() {
        validateSignerKey();
        initDummyPasswordHash();
    }

    void validateSignerKey() {
        if (signerKey.getBytes().length < 64) {
            throw new IllegalStateException("JWT_SIGNER_KEY phải dài tối thiểu 64 byte (HS512)");
        }
    }

    void initDummyPasswordHash() {
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public AuthenticationResponse authenticate(AuthenticationRequest request) throws JOSEException {
        var user = userRepository.findByUsername(request.getUsername()).orElse(null);

        // Luôn chạy BCrypt một lần, dù user có tồn tại hay không
        String hashToCheck = (user != null) ? user.getPassword() : dummyPasswordHash;
        boolean passwordMatches = passwordEncoder.matches(request.getPassword(), hashToCheck);

        // Sai username và sai mật khẩu trả về cùng một lỗi
        if (user == null || !passwordMatches)
            throw new AppException(ErrorCode.INVALID_CREDENTIALS);

        // Chỉ báo chưa xác thực email khi đã đúng mật khẩu

        if(!user.isEmailVerified())
            throw new AppException(ErrorCode.EMAIL_NOT_VERIFIED);

        return issueToken(user);
    }

    /**
     * Cấp một phiên đăng nhập mới (access token + refresh token) cho user đã được xác thực.
     * Dùng khi đăng nhập và khi đổi mật khẩu.
     */
    public AuthenticationResponse issueToken(User user) throws JOSEException {
        return response(user, refreshTokenService.issue(user));
    }

    private AuthenticationResponse response(User user, String refreshToken) throws JOSEException {
        return AuthenticationResponse.builder()
                .token(generateToken(user))
                .authenticated(true)
                .refreshToken(refreshToken)
                .build();
    }

    public IntrospectResponse introspect(IntrospectRequest request)
            throws JOSEException, ParseException {
        var token = request.getToken();
        boolean isValid = true;

        try {
            verifyToken(token);
        } catch (AppException | ParseException e) {
            // Token sai định dạng cũng chỉ là token không hợp lệ
            isValid = false;
        }


        return IntrospectResponse.builder()
                .valid(isValid)
                .build();

    }

    private String generateToken(User user) throws JOSEException {
        JWSHeader jwsHeader = new JWSHeader(JWSAlgorithm.HS512);

        JWTClaimsSet jwtClaimsSet = new JWTClaimsSet.Builder()
                .subject(user.getUsername())
                .issuer("ihqqq.me")
                .issueTime(new Date())
                .expirationTime(new Date(Instant.now().plus(validDuration, ChronoUnit.SECONDS).toEpochMilli()))
                .jwtID(UUID.randomUUID().toString())
                .claim("scope", buildScope(user))
                .build();

        Payload payload = new Payload(jwtClaimsSet.toJSONObject());
        JWSObject jwtObject = new JWSObject(jwsHeader, payload);

        jwtObject.sign(new MACSigner(signerKey.getBytes()));

        return jwtObject.serialize();

    }

    private String buildScope(User user) {
        StringJoiner scope = new StringJoiner(" ");
        if(!CollectionUtils.isEmpty(user.getRoles()))
            user.getRoles().forEach(role -> {
                scope.add("ROLE_" + role.getName());
                if(!CollectionUtils.isEmpty(role.getPermissions()))
                    role.getPermissions().forEach(permission -> scope.add(permission.getName()));
            });

        return scope.toString();
    }

    private SignedJWT verifyToken(String token) throws JOSEException, ParseException {
        if (token == null || token.isBlank())
            throw new AppException(ErrorCode.UNAUTHENTICATED);

        SignedJWT signedJWT = SignedJWT.parse(token);

        // Kiểm tra chữ ký trước, chỉ đọc claim của token do chính hệ thống ký
        if (!hasValidSignature(signedJWT))
            throw new AppException(ErrorCode.UNAUTHENTICATED);

        JWTClaimsSet claims = signedJWT.getJWTClaimsSet();
        Date expiryTime = claims.getExpirationTime();

        if (expiryTime == null || !expiryTime.after(new Date()))
            throw new AppException(ErrorCode.UNAUTHENTICATED);

        if(invalidatedTokenRepository.existsById(signedJWT.getJWTClaimsSet().getJWTID()))
            throw new AppException(ErrorCode.UNAUTHENTICATED);

        // User đã bị xóa, hoặc token phát hành trước lần đổi mật khẩu / đổi quyền gần nhất
        if (isSessionRevoked(claims))
            throw new AppException(ErrorCode.UNAUTHENTICATED);

        return signedJWT;
    }

    private boolean hasValidSignature(SignedJWT signedJWT) throws JOSEException {
        JWSVerifier verifier = new MACVerifier(signerKey.getBytes());
        // Token khai báo thuật toán khác HMAC: verify() sẽ ném JOSEException, coi như sai chữ ký
        return verifier.supportedJWSAlgorithms().contains(signedJWT.getHeader().getAlgorithm())
                && signedJWT.verify(verifier);
    }

    private boolean isSessionRevoked(JWTClaimsSet claims) {
        Date issueTime = claims.getIssueTime();
        if (issueTime == null) {
            return true; // token do hệ thống phát hành luôn có thời điểm phát hành
        }
        LocalDateTime issuedAt = LocalDateTime.ofInstant(issueTime.toInstant(), ZoneId.systemDefault());

        // Không tìm thấy user nghĩa là tài khoản đã bị xóa -> từ chối.
        // createdAt chặn trường hợp username bị xóa rồi được đăng ký lại: token cũ không dùng được cho tài khoản mới
        return userRepository.findSessionStateByUsername(claims.getSubject())
                .map(state -> Stream.of(state.createdAt(), state.passwordChangedAt(), state.rolesChangedAt())
                        .filter(Objects::nonNull)
                        // iat trong JWT chỉ chính xác đến giây, nên so sánh theo giây: phiên đăng nhập mới
                        // ngay sau thay đổi (cùng giây) không bị từ chối nhầm
                        .anyMatch(changedAt -> issuedAt.isBefore(changedAt.truncatedTo(ChronoUnit.SECONDS))))
                .orElse(true);
    }


    /** Xóa phiên refresh và, nếu client gửi kèm access token còn hạn, vô hiệu luôn token đó. */
    public void logout(String refreshToken, String accessToken) throws ParseException, JOSEException {
        refreshTokenService.revoke(refreshToken);

        SignedJWT signedJWT;
        try {
            signedJWT = verifyToken(accessToken);
        } catch (AppException | ParseException e) {
            return; // không gửi, sai hoặc đã hết hạn: không còn gì để vô hiệu
        }

        InvalidatedToken invalidatedToken = InvalidatedToken.builder()
                .id(signedJWT.getJWTClaimsSet().getJWTID())
                .expiryTime(signedJWT.getJWTClaimsSet().getExpirationTime())
                .build();
        try {
            invalidatedTokenRepository.saveAndFlush(invalidatedToken);
        } catch (DataIntegrityViolationException e) {
            // Request khác vừa vô hiệu token này
        }
    }

    // Quyền (scope) được đọc lại từ DB nên đổi role có hiệu lực ngay ở lần refresh kế tiếp
    @Transactional(noRollbackFor = AppException.class)
    public AuthenticationResponse refreshToken(String refreshToken) throws JOSEException {
        var rotation = refreshTokenService.rotate(refreshToken);
        return response(rotation.user(), rotation.refreshToken());
    }

    /** Xóa access token đã vô hiệu và refresh token đã hết hạn. */
    @Transactional
    public void cleanupInvalidatedTokens() {
        invalidatedTokenRepository.deleteAllExpired(new Date());
        refreshTokenService.deleteExpired();
    }
}
