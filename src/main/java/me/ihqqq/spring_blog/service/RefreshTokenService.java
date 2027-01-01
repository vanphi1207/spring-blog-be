package me.ihqqq.spring_blog.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.ihqqq.spring_blog.entity.RefreshToken;
import me.ihqqq.spring_blog.entity.User;
import me.ihqqq.spring_blog.exception.AppException;
import me.ihqqq.spring_blog.exception.ErrorCode;
import me.ihqqq.spring_blog.repository.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    public record Rotation(User user, String refreshToken) {}

    private final RefreshTokenRepository repository;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${jwt.refreshable-duration}")
    private long refreshableDuration;

    @Transactional
    public String issue(User user) {
        return save(user, UUID.randomUUID().toString(), LocalDateTime.now().plusSeconds(refreshableDuration));
    }

    // noRollbackFor: khi phát hiện dùng lại, việc xóa cả phiên phải được commit dù request bị từ chối
    @Transactional(noRollbackFor = AppException.class)
    public Rotation rotate(String rawToken) {
        RefreshToken current = find(rawToken);
        LocalDateTime now = LocalDateTime.now();

        if (current.getUsedAt() != null) {
            revokeReused(current);
        }

        User user = current.getUser();
        boolean beforePasswordChange = user.getPasswordChangedAt() != null
                && current.getCreatedAt().isBefore(user.getPasswordChangedAt());
        if (!current.getExpiresAt().isAfter(now) || beforePasswordChange) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }

        if (repository.markUsed(current.getId(), now) == 0) {
            revokeReused(current);
        }

        // Giữ nguyên hạn của lần đăng nhập đầu, không gia hạn vô thời hạn
        return new Rotation(user, save(user, current.getFamilyId(), current.getExpiresAt()));
    }

    /** Đăng xuất: xóa cả phiên. Token không tồn tại thì bỏ qua. */
    @Transactional
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        repository.findByTokenHash(hash(rawToken))
                .ifPresent(token -> repository.deleteByFamilyId(token.getFamilyId()));
    }

    @Transactional
    public void deleteExpired() {
        repository.deleteAllExpired(LocalDateTime.now());
    }

    private RefreshToken find(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        return repository.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new AppException(ErrorCode.UNAUTHENTICATED));
    }

    private void revokeReused(RefreshToken token) {
        log.warn("Refresh token reuse detected, revoking session {}", token.getFamilyId());
        repository.deleteByFamilyId(token.getFamilyId());
        throw new AppException(ErrorCode.UNAUTHENTICATED);
    }

    private String save(User user, String familyId, LocalDateTime expiresAt) {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        repository.save(RefreshToken.builder()
                .tokenHash(hash(rawToken))
                .familyId(familyId)
                .user(user)
                .createdAt(LocalDateTime.now())
                .expiresAt(expiresAt)
                .build());
        return rawToken;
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
