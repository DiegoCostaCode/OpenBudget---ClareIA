package br.com.diegocosta.openbudget.auth.service;

import br.com.diegocosta.openbudget.auth.dto.emailverification.*;
import br.com.diegocosta.openbudget.auth.model.EmailVerificationToken;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.repositories.EmailVerificationTokenRepository;
import br.com.diegocosta.openbudget.auth.repositories.UserRepository;
import br.com.diegocosta.openbudget.common.exception.InvalidVerificationCodeException;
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

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private static final String GENERIC_RESEND_MESSAGE =
            "If the email is registered and unverified, a verification code has been sent.";
    private static final String AUTHENTICATED_RESEND_MESSAGE =
            "Verification code has been sent to your email.";
    private static final String ALREADY_VERIFIED_MESSAGE =
            "Email is already verified.";
    private static final String VERIFIED_SUCCESS_MESSAGE =
            "Email verified successfully.";
    private static final String INVALID_CODE_MESSAGE =
            "Invalid or expired verification code";
    private static final String DUMMY_CODE_HASH =
            "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy";

    private final UserRepository userRepository;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailSender emailSender;

    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.security.email-verification.code-ttl-minutes:15}")
    private long codeTtlMinutes = 15;

    @Value("${app.security.email-verification.cooldown-seconds:60}")
    private long cooldownSeconds = 60;

    @Value("${app.security.email-verification.max-attempts:5}")
    private int maxAttempts = 5;

    public RequiredInfoResponseDTO getRequiredInfo(User user) {
        List<RequiredAccountInfo> pending = new ArrayList<>();
        if (!user.isEmailVerified()) {
            pending.add(RequiredAccountInfo.EMAIL_VERIFICATION);
        }
        return new RequiredInfoResponseDTO(
                pending.isEmpty(),
                user.isEmailVerified(),
                List.copyOf(pending)
        );
    }

    @Transactional
    public void sendInitialVerificationCode(User user) {
        issueAndSendCode(user, LocalDateTime.now());
    }

    @Transactional
    public EmailVerificationMessageResponseDTO resendVerificationCode(
            Optional<User> authenticatedUser,
            ResendEmailVerificationRequestDTO request
    ) {
        LocalDateTime now = LocalDateTime.now();

        if (authenticatedUser.isPresent()) {
            User user = authenticatedUser.get();
            if (request != null && request.email() != null && !request.email().isBlank()
                    && !request.email().trim().equalsIgnoreCase(user.getEmail())) {
                throw new IllegalArgumentException("Email does not match the authenticated account");
            }
            if (user.isEmailVerified()) {
                return new EmailVerificationMessageResponseDTO(ALREADY_VERIFIED_MESSAGE);
            }
            enforceCooldown(user, now);
            issueAndSendCode(user, now);
            return new EmailVerificationMessageResponseDTO(AUTHENTICATED_RESEND_MESSAGE);
        }

        if (request == null || request.email() == null || request.email().isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }

        String normalizedEmail = request.email().trim();
        Optional<User> userOptional = userRepository.findByEmail(normalizedEmail);
        if (userOptional.isEmpty()) {
            log.debug("Email verification resend requested for unregistered email");
            return new EmailVerificationMessageResponseDTO(GENERIC_RESEND_MESSAGE);
        }

        User user = userOptional.get();
        if (user.isEmailVerified()) {
            log.debug("Email verification resend requested for already verified email");
            return new EmailVerificationMessageResponseDTO(GENERIC_RESEND_MESSAGE);
        }

        enforceCooldown(user, now);
        issueAndSendCode(user, now);
        return new EmailVerificationMessageResponseDTO(GENERIC_RESEND_MESSAGE);
    }

    @Transactional(noRollbackFor = InvalidVerificationCodeException.class)
    public EmailVerificationMessageResponseDTO verifyEmail(
            Optional<User> authenticatedUser,
            VerifyEmailRequestDTO request
    ) {
        User user;
        if (authenticatedUser.isPresent()) {
            user = authenticatedUser.get();
            if (request.email() != null && !request.email().isBlank()
                    && !request.email().trim().equalsIgnoreCase(user.getEmail())) {
                passwordEncoder.matches(request.code(), DUMMY_CODE_HASH);
                throw new InvalidVerificationCodeException(INVALID_CODE_MESSAGE);
            }
            if (user.isEmailVerified()) {
                return new EmailVerificationMessageResponseDTO(ALREADY_VERIFIED_MESSAGE);
            }
        } else {
            if (request.email() == null || request.email().isBlank()) {
                throw new IllegalArgumentException("Email is required");
            }
            Optional<User> userOptional = userRepository.findByEmail(request.email().trim());
            if (userOptional.isEmpty() || userOptional.get().isEmailVerified()) {
                passwordEncoder.matches(request.code(), DUMMY_CODE_HASH);
                throw new InvalidVerificationCodeException(INVALID_CODE_MESSAGE);
            }
            user = userOptional.get();
        }

        Optional<EmailVerificationToken> tokenOptional = emailVerificationTokenRepository
                .findTopByUser_IdAndInvalidatedFalseAndVerifiedAtIsNullOrderByCreatedAtDesc(user.getId());
        if (tokenOptional.isEmpty()) {
            passwordEncoder.matches(request.code(), DUMMY_CODE_HASH);
            throw new InvalidVerificationCodeException(INVALID_CODE_MESSAGE);
        }

        EmailVerificationToken token = tokenOptional.get();
        LocalDateTime now = LocalDateTime.now();

        if (token.getCodeExpiresAt().isBefore(now)) {
            passwordEncoder.matches(request.code(), DUMMY_CODE_HASH);
            token.setInvalidated(true);
            emailVerificationTokenRepository.save(token);
            throw new InvalidVerificationCodeException(INVALID_CODE_MESSAGE);
        }

        if (token.getFailedAttempts() >= maxAttempts) {
            passwordEncoder.matches(request.code(), DUMMY_CODE_HASH);
            token.setInvalidated(true);
            emailVerificationTokenRepository.save(token);
            throw new InvalidVerificationCodeException(INVALID_CODE_MESSAGE);
        }

        if (!passwordEncoder.matches(request.code(), token.getCodeHash())) {
            int updatedAttempts = token.getFailedAttempts() + 1;
            token.setFailedAttempts(updatedAttempts);
            if (updatedAttempts >= maxAttempts) {
                token.setInvalidated(true);
            }
            emailVerificationTokenRepository.save(token);
            throw new InvalidVerificationCodeException(INVALID_CODE_MESSAGE);
        }

        token.setVerifiedAt(now);
        token.setInvalidated(true);
        emailVerificationTokenRepository.save(token);

        user.setEmailVerified(true);
        user.setEmailVerifiedAt(now);
        userRepository.save(user);

        log.info("Email verification completed successfully for user {}", user.getEmail());

        return new EmailVerificationMessageResponseDTO(VERIFIED_SUCCESS_MESSAGE);
    }

    private void enforceCooldown(User user, LocalDateTime now) {
        emailVerificationTokenRepository.findTopByUser_IdOrderByCreatedAtDesc(user.getId())
                .ifPresent(latestToken -> {
                    LocalDateTime createdAt = latestToken.getCreatedAt();
                    if (createdAt != null && createdAt.plusSeconds(cooldownSeconds).isAfter(now)) {
                        long retryAfterSeconds = Math.max(
                                1L,
                                Duration.between(now, createdAt.plusSeconds(cooldownSeconds)).toSeconds()
                        );
                        throw new TooManyRequestsException(
                                "Please wait " + retryAfterSeconds + " seconds before requesting a new verification code.",
                                retryAfterSeconds
                        );
                    }
                });
    }

    private void issueAndSendCode(User user, LocalDateTime now) {
        emailVerificationTokenRepository.invalidateActiveTokensByUserId(user.getId());

        String code = generateSixDigitCode();

        EmailVerificationToken token = new EmailVerificationToken();
        token.setUser(user);
        token.setCodeHash(passwordEncoder.encode(code));
        token.setCodeExpiresAt(now.plusMinutes(codeTtlMinutes));
        token.setFailedAttempts(0);
        token.setInvalidated(false);

        emailVerificationTokenRepository.save(token);

        String recipientName = user.getName() != null ? user.getName() : "";
        emailSender.send(new EmailMessage(
                user.getEmail(),
                user.getName(),
                EmailTemplate.EMAIL_VERIFICATION,
                Map.of(
                        "name", recipientName,
                        "code", code,
                        "ttlMinutes", codeTtlMinutes
                )
        ));
    }

    private String generateSixDigitCode() {
        return String.format("%06d", secureRandom.nextInt(1_000_000));
    }
}
