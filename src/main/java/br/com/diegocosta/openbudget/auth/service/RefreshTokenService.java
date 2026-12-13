package br.com.diegocosta.openbudget.auth.service;

import br.com.diegocosta.openbudget.auth.model.RefreshToken;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.repositories.RefreshTokenRepository;
import br.com.diegocosta.openbudget.common.exception.InvalidRefreshTokenException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final String INVALID_REFRESH_TOKEN_MESSAGE = "Invalid or expired refresh token";

    private final RefreshTokenRepository refreshTokenRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${api.security.token.refresh-token-expiration:43200}")
    private long defaultExpirationSeconds = 43200;

    @Value("${api.security.token.refresh-token-remember-me-expiration:1209600}")
    private long rememberMeExpirationSeconds = 1209600;

    public record IssuedRefreshToken(String rawToken, boolean rememberMe, long ttlSeconds) {
    }

    public record RotatedSession(User user, IssuedRefreshToken refreshToken) {
    }

    @Transactional
    public IssuedRefreshToken issue(User user, boolean rememberMe) {
        return createAndPersistToken(user, UUID.randomUUID(), rememberMe, LocalDateTime.now());
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public RotatedSession rotate(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new InvalidRefreshTokenException(INVALID_REFRESH_TOKEN_MESSAGE);
        }

        String tokenHash = sha256Hex(rawRefreshToken.trim());
        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidRefreshTokenException(INVALID_REFRESH_TOKEN_MESSAGE));

        LocalDateTime now = LocalDateTime.now();

        if (existing.getRevokedAt() != null) {
            log.warn(
                    "Detected refresh token reuse for family {}. Revoking all active tokens in family.",
                    existing.getFamilyId()
            );
            refreshTokenRepository.revokeActiveByFamilyId(existing.getFamilyId(), now);
            throw new InvalidRefreshTokenException(INVALID_REFRESH_TOKEN_MESSAGE);
        }

        if (existing.getExpiresAt().isBefore(now)) {
            existing.setRevokedAt(now);
            refreshTokenRepository.save(existing);
            throw new InvalidRefreshTokenException(INVALID_REFRESH_TOKEN_MESSAGE);
        }

        User user = existing.getUser();
        // Ensure lazy proxy is initialized within the active transaction
        user.getEmail();

        IssuedRefreshToken nextToken = createAndPersistToken(
                user,
                existing.getFamilyId(),
                existing.isRememberMe(),
                now
        );

        existing.setRevokedAt(now);
        existing.setReplacedByHash(sha256Hex(nextToken.rawToken()));
        refreshTokenRepository.save(existing);

        return new RotatedSession(user, nextToken);
    }

    @Transactional
    public void revokeByRawToken(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }

        String tokenHash = sha256Hex(rawRefreshToken.trim());
        Optional<RefreshToken> existingOptional = refreshTokenRepository.findByTokenHash(tokenHash);
        if (existingOptional.isEmpty()) {
            return;
        }

        RefreshToken existing = existingOptional.get();
        refreshTokenRepository.revokeActiveByFamilyId(existing.getFamilyId(), LocalDateTime.now());
    }

    @Transactional
    public void revokeAllForUser(UUID userId) {
        if (userId == null) {
            return;
        }
        refreshTokenRepository.revokeActiveByUserId(userId, LocalDateTime.now());
    }

    private IssuedRefreshToken createAndPersistToken(
            User user,
            UUID familyId,
            boolean rememberMe,
            LocalDateTime now
    ) {
        String rawToken = generateStrongToken();
        long ttlSeconds = rememberMe ? rememberMeExpirationSeconds : defaultExpirationSeconds;

        RefreshToken entity = new RefreshToken();
        entity.setUser(user);
        entity.setTokenHash(sha256Hex(rawToken));
        entity.setFamilyId(familyId);
        entity.setRememberMe(rememberMe);
        entity.setExpiresAt(now.plusSeconds(ttlSeconds));

        refreshTokenRepository.save(entity);

        return new IssuedRefreshToken(rawToken, rememberMe, ttlSeconds);
    }

    private String generateStrongToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }
}
