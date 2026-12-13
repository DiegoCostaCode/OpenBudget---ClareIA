package br.com.diegocosta.openbudget.auth.service;

import br.com.diegocosta.openbudget.auth.dto.passwordreset.*;
import br.com.diegocosta.openbudget.auth.model.PasswordHistory;
import br.com.diegocosta.openbudget.auth.model.PasswordResetToken;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.repositories.PasswordHistoryRepository;
import br.com.diegocosta.openbudget.auth.repositories.PasswordResetTokenRepository;
import br.com.diegocosta.openbudget.auth.repositories.UserRepository;
import br.com.diegocosta.openbudget.common.exception.InvalidResetCodeException;
import br.com.diegocosta.openbudget.common.exception.TooManyRequestsException;
import br.com.diegocosta.openbudget.common.mail.EmailMessage;
import br.com.diegocosta.openbudget.common.mail.EmailSender;
import br.com.diegocosta.openbudget.common.mail.EmailTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final String GENERIC_FORGOT_PASSWORD_MESSAGE =
            "If the email is registered, a verification code has been sent.";
    private static final String INVALID_CODE_MESSAGE =
            "Invalid or expired reset code";
    private static final String INVALID_RESET_TOKEN_MESSAGE =
            "Invalid or expired reset token";
    private static final String PASSWORD_REJECTED_MESSAGE =
            "Password does not meet security requirements";
    private static final String DUMMY_CODE_HASH =
            "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordHistoryRepository passwordHistoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailSender emailSender;
    private final LoginAttemptService loginAttemptService;
    private final RefreshTokenService refreshTokenService;

    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.security.password-reset.code-ttl-minutes:15}")
    private long codeTtlMinutes = 15;

    @Value("${app.security.password-reset.reset-token-ttl-minutes:10}")
    private long resetTokenTtlMinutes = 10;

    @Value("${app.security.password-reset.cooldown-seconds:60}")
    private long cooldownSeconds = 60;

    @Value("${app.security.password-reset.max-attempts:5}")
    private int maxAttempts = 5;

    @Transactional
    public PasswordResetMessageResponseDTO requestPasswordReset(ForgotPasswordRequestDTO request) {
        String normalizedEmail = request.email().trim();
        Optional<User> userOptional = userRepository.findByEmail(normalizedEmail);

        if (userOptional.isEmpty()) {
            log.debug("Password reset requested for unregistered email");
            return new PasswordResetMessageResponseDTO(GENERIC_FORGOT_PASSWORD_MESSAGE);
        }

        User user = userOptional.get();
        LocalDateTime now = LocalDateTime.now();

        passwordResetTokenRepository.findTopByUser_IdOrderByCreatedAtDesc(user.getId())
                .ifPresent(latestToken -> {
                    LocalDateTime createdAt = latestToken.getCreatedAt();
                    if (createdAt != null && createdAt.plusSeconds(cooldownSeconds).isAfter(now)) {
                        long retryAfterSeconds = Math.max(
                                1L,
                                Duration.between(now, createdAt.plusSeconds(cooldownSeconds)).toSeconds()
                        );
                        throw new TooManyRequestsException(
                                "Please wait " + retryAfterSeconds + " seconds before requesting a new reset code.",
                                retryAfterSeconds
                        );
                    }
                });

        passwordResetTokenRepository.invalidateActiveTokensByUserId(user.getId());

        String code = generateSixDigitCode();

        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setCodeHash(passwordEncoder.encode(code));
        token.setCodeExpiresAt(now.plusMinutes(codeTtlMinutes));
        token.setFailedAttempts(0);
        token.setInvalidated(false);

        passwordResetTokenRepository.save(token);

        String recipientName = user.getName() != null ? user.getName() : "";
        emailSender.send(new EmailMessage(
                user.getEmail(),
                user.getName(),
                EmailTemplate.PASSWORD_RESET,
                Map.of(
                        "name", recipientName,
                        "code", code,
                        "ttlMinutes", codeTtlMinutes
                )
        ));

        return new PasswordResetMessageResponseDTO(GENERIC_FORGOT_PASSWORD_MESSAGE);
    }

    @Transactional(noRollbackFor = InvalidResetCodeException.class)
    public VerifyResetCodeResponseDTO verifyResetCode(VerifyResetCodeRequestDTO request) {
        String normalizedEmail = request.email().trim();
        Optional<User> userOptional = userRepository.findByEmail(normalizedEmail);
        if (userOptional.isEmpty()) {
            passwordEncoder.matches(request.code(), DUMMY_CODE_HASH);
            throw new InvalidResetCodeException(INVALID_CODE_MESSAGE);
        }

        User user = userOptional.get();
        Optional<PasswordResetToken> tokenOptional = passwordResetTokenRepository
                .findTopByUser_IdAndInvalidatedFalseAndUsedAtIsNullAndVerifiedAtIsNullOrderByCreatedAtDesc(user.getId());
        if (tokenOptional.isEmpty()) {
            passwordEncoder.matches(request.code(), DUMMY_CODE_HASH);
            throw new InvalidResetCodeException(INVALID_CODE_MESSAGE);
        }

        PasswordResetToken token = tokenOptional.get();
        LocalDateTime now = LocalDateTime.now();

        if (token.getCodeExpiresAt().isBefore(now)) {
            passwordEncoder.matches(request.code(), DUMMY_CODE_HASH);
            token.setInvalidated(true);
            passwordResetTokenRepository.save(token);
            throw new InvalidResetCodeException(INVALID_CODE_MESSAGE);
        }

        if (token.getFailedAttempts() >= maxAttempts) {
            passwordEncoder.matches(request.code(), DUMMY_CODE_HASH);
            token.setInvalidated(true);
            passwordResetTokenRepository.save(token);
            throw new InvalidResetCodeException(INVALID_CODE_MESSAGE);
        }

        if (!passwordEncoder.matches(request.code(), token.getCodeHash())) {
            int updatedAttempts = token.getFailedAttempts() + 1;
            token.setFailedAttempts(updatedAttempts);
            if (updatedAttempts >= maxAttempts) {
                token.setInvalidated(true);
            }
            passwordResetTokenRepository.save(token);
            throw new InvalidResetCodeException(INVALID_CODE_MESSAGE);
        }

        String rawResetToken = generateStrongResetToken();
        token.setVerifiedAt(now);
        token.setResetTokenHash(sha256Hex(rawResetToken));
        token.setResetTokenExpiresAt(now.plusMinutes(resetTokenTtlMinutes));
        passwordResetTokenRepository.save(token);

        return new VerifyResetCodeResponseDTO(rawResetToken, resetTokenTtlMinutes * 60L);
    }

    @Transactional
    public PasswordResetMessageResponseDTO resetPassword(ResetPasswordRequestDTO request) {
        String tokenHash = sha256Hex(request.resetToken().trim());
        PasswordResetToken token = passwordResetTokenRepository.findByResetTokenHash(tokenHash)
                .orElseThrow(() -> new InvalidResetCodeException(INVALID_RESET_TOKEN_MESSAGE));

        LocalDateTime now = LocalDateTime.now();

        if (token.isInvalidated()
                || token.getVerifiedAt() == null
                || token.getUsedAt() != null
                || token.getResetTokenExpiresAt() == null
                || token.getResetTokenExpiresAt().isBefore(now)) {
            throw new InvalidResetCodeException(INVALID_RESET_TOKEN_MESSAGE);
        }

        User user = token.getUser();
        ensurePasswordNotPreviouslyUsed(user, request.newPassword());

        String encodedNewPassword = passwordEncoder.encode(request.newPassword());
        user.setPassword(encodedNewPassword);
        userRepository.save(user);

        PasswordHistory historyEntry = new PasswordHistory();
        historyEntry.setUser(user);
        historyEntry.setPasswordHash(encodedNewPassword);
        passwordHistoryRepository.save(historyEntry);

        loginAttemptService.resetAttempts(user);
        refreshTokenService.revokeAllForUser(user.getId());

        token.setUsedAt(now);
        token.setInvalidated(true);
        passwordResetTokenRepository.save(token);

        log.info("Password reset completed successfully for user {}", user.getEmail());

        return new PasswordResetMessageResponseDTO("Password has been reset successfully.");
    }

    private void ensurePasswordNotPreviouslyUsed(User user, String rawNewPassword) {
        if (user.getPassword() != null && passwordEncoder.matches(rawNewPassword, user.getPassword())) {
            throw new IllegalArgumentException(PASSWORD_REJECTED_MESSAGE);
        }

        boolean reused = passwordHistoryRepository.findAllByUser_IdOrderByCreatedAtDesc(user.getId())
                .stream()
                .anyMatch(history -> passwordEncoder.matches(rawNewPassword, history.getPasswordHash()));

        if (reused) {
            throw new IllegalArgumentException(PASSWORD_REJECTED_MESSAGE);
        }
    }

    private String generateSixDigitCode() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }

    private String generateStrongResetToken() {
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
