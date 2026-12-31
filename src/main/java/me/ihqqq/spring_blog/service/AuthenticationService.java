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
import me.ihqqq.spring_blog.dto.request.LogoutRequest;
import me.ihqqq.spring_blog.dto.request.RefreshRequest;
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

    static final String REFRESH_EXPIRY_CLAIM = "refresh_exp";

    UserRepository userRepository;
    InvalidatedTokenRepository invalidatedTokenRepository;
    PasswordEncoder passwordEncoder;

    // Hash giả để vẫn tốn thời gian BCrypt khi username không tồn tại (chống dò username qua thời gian phản hồi)
    @NonFinal
    String dummyPasswordHash;

    @NonFinal
    @Value("${jwt.signerKey}")
    protected String signerKey;

    @NonFinal
    @Value("${jwt.valid-duration}")
    protected long validDuration;

    @NonFinal
    @Value("${jwt.refreshable-duration}")
    protected long refreshableDuration;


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
     * Cấp một phiên đăng nhập mới (access token kèm mốc refresh mới) cho user đã được xác thực.
     * Dùng khi đăng nhập và khi đổi mật khẩu (các phiên cũ bị vô hiệu nên cấp luôn token mới cho phiên hiện tại).
     */
    public AuthenticationResponse issueToken(User user) throws JOSEException {
        // Mốc cuối cùng token (và mọi token được refresh từ nó) còn dùng được để refresh
        Date refreshExpiry = new Date(Instant.now().plus(refreshableDuration, ChronoUnit.SECONDS).toEpochMilli());
        var token = generateToken(user, refreshExpiry);

        return AuthenticationResponse.builder()
                .token(token)
                .authenticated(true)
                .build();
    }

    public IntrospectResponse introspect(IntrospectRequest request)
            throws JOSEException, ParseException {
        var token = request.getToken();
        boolean isValid = true;

        try {
            verifyToken(token, false);
        } catch (AppException | ParseException e) {
            // Token sai định dạng cũng chỉ là token không hợp lệ
            isValid = false;
        }


        return IntrospectResponse.builder()
                .valid(isValid)
                .build();

    }

    private String generateToken(User user, Date refreshExpiry) throws JOSEException {
        JWSHeader jwsHeader = new JWSHeader(JWSAlgorithm.HS512);

        JWTClaimsSet jwtClaimsSet = new JWTClaimsSet.Builder()
                .subject(user.getUsername())
                .issuer("ihqqq.me")
                .issueTime(new Date())
                .expirationTime(new Date(Instant.now().plus(validDuration, ChronoUnit.SECONDS).toEpochMilli()))
                .jwtID(UUID.randomUUID().toString())
                .claim("scope", buildScope(user))
                .claim(REFRESH_EXPIRY_CLAIM, refreshExpiry)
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

    private SignedJWT verifyToken(String token, boolean isRefresh) throws JOSEException, ParseException {
        if (token == null || token.isBlank())
            throw new AppException(ErrorCode.UNAUTHENTICATED);

        SignedJWT signedJWT = SignedJWT.parse(token);

        // Kiểm tra chữ ký trước, chỉ đọc claim của token do chính hệ thống ký
        if (!hasValidSignature(signedJWT))
            throw new AppException(ErrorCode.UNAUTHENTICATED);

        JWTClaimsSet claims = signedJWT.getJWTClaimsSet();
        Date expiryTime = isRefresh ? getRefreshExpiry(claims) : claims.getExpirationTime();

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


    public void logout(LogoutRequest request) throws ParseException, JOSEException {
        var signToken = verifyToken(request.getToken(), true);

        String jit = signToken.getJWTClaimsSet().getJWTID();
        // Lưu mốc hết hạn refresh (không phải exp của access token) để token không refresh lại được
        Date expiryTime = getRefreshExpiry(signToken.getJWTClaimsSet());

        InvalidatedToken invalidatedToken = InvalidatedToken.builder()
                .id(jit)
                .expiryTime(expiryTime)
                .build();

        try {
            invalidatedTokenRepository.saveAndFlush(invalidatedToken);
        } catch (DataIntegrityViolationException e) {
            // Một request khác vừa vô hiệu token này -> mục đích đăng xuất đã đạt, không cần báo lỗi
        }
    }

    public AuthenticationResponse refreshToken(RefreshRequest request)
            throws ParseException, JOSEException {
        var signedJWT = verifyToken(request.getToken(), true);

        var jit = signedJWT.getJWTClaimsSet().getJWTID();
        // Token mới thừa hưởng nguyên mốc refresh cũ -> không thể refresh kéo dài vô hạn
        var refreshExpiry = getRefreshExpiry(signedJWT.getJWTClaimsSet());

        InvalidatedToken invalidatedToken =
                InvalidatedToken.builder().id(jit).expiryTime(refreshExpiry).build();

        // verifyToken chỉ lọc được token đã hủy từ trước. Khi nhiều request chạy cùng lúc,
        // khóa chính đảm bảo chỉ một request insert được và được cấp token mới
        try {
            invalidatedTokenRepository.saveAndFlush(invalidatedToken);
        } catch (DataIntegrityViolationException e) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }

        var username = signedJWT.getJWTClaimsSet().getSubject();

        var user =
                userRepository.findByUsername(username).orElseThrow(() -> new AppException(ErrorCode.UNAUTHENTICATED));

        var token = generateToken(user, refreshExpiry);

        return AuthenticationResponse.builder().token(token).authenticated(true).build();
    }

    /**
     * Mốc hết hạn refresh của token: lấy từ claim refresh_exp.
     * Token cũ (phát hành trước khi có claim này) dùng cách tính cũ: iat + refreshable-duration.
     */
    private Date getRefreshExpiry(JWTClaimsSet claims) throws ParseException {
        Date refreshExpiry = claims.getDateClaim(REFRESH_EXPIRY_CLAIM);
        if (refreshExpiry != null) {
            return refreshExpiry;
        }
        return new Date(claims.getIssueTime().toInstant()
                .plus(refreshableDuration, ChronoUnit.SECONDS)
                .toEpochMilli());
    }

    /**
     * Xóa các token đã bị vô hiệu hóa mà không còn khả năng dùng lại.
     * Giữ thêm một khoảng bằng refreshable-duration làm vùng đệm để các dòng cũ
     * (trước đây lưu exp thay vì mốc refresh) không bị xóa quá sớm.
     */
    @Transactional
    public void cleanupInvalidatedTokens() {
        Date cutoff = new Date(Instant.now().minus(refreshableDuration, ChronoUnit.SECONDS).toEpochMilli());
        invalidatedTokenRepository.deleteAllExpired(cutoff);
    }
}