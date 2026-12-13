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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailVerificationTokenRepository tokenRepository;

    @Mock
    private EmailSender emailSender;

    private PasswordEncoder passwordEncoder;
    private EmailVerificationService service;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        service = new EmailVerificationService(userRepository, tokenRepository, passwordEncoder, emailSender);
    }

    @Test
    @DisplayName("getRequiredInfo returns pending EMAIL_VERIFICATION for unverified user")
    void shouldReturnPendingEmailVerificationForUnverifiedUser() {
        User user = createUser(false);

        RequiredInfoResponseDTO response = service.getRequiredInfo(user);

        assertFalse(response.completed());
        assertFalse(response.emailVerified());
        assertEquals(List.of(RequiredAccountInfo.EMAIL_VERIFICATION), response.pendingRequirements());
    }

    @Test
    @DisplayName("getRequiredInfo returns completed true and empty requirements for verified user")
    void shouldReturnCompletedForVerifiedUser() {
        User user = createUser(true);

        RequiredInfoResponseDTO response = service.getRequiredInfo(user);

        assertTrue(response.completed());
        assertTrue(response.emailVerified());
        assertTrue(response.pendingRequirements().isEmpty());
    }

    @Test
    @DisplayName("sendInitialVerificationCode generates BCrypt 6-digit OTP and dispatches EMAIL_VERIFICATION template")
    void shouldSendInitialVerificationCode() {
        User user = createUser(false);

        service.sendInitialVerificationCode(user);

        verify(tokenRepository).invalidateActiveTokensByUserId(user.getId());

        ArgumentCaptor<EmailVerificationToken> tokenCaptor = ArgumentCaptor.forClass(EmailVerificationToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());

        ArgumentCaptor<EmailMessage> mailCaptor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailSender).send(mailCaptor.capture());

        EmailMessage message = mailCaptor.getValue();
        assertEquals(user.getEmail(), message.toEmail());
        assertEquals(EmailTemplate.EMAIL_VERIFICATION, message.template());
        String code = (String) message.params().get("code");
        assertNotNull(code);
        assertTrue(code.matches("^\\d{6}$"));
        assertEquals("Diego", message.params().get("name"));
        assertEquals(15L, message.params().get("ttlMinutes"));

        EmailVerificationToken savedToken = tokenCaptor.getValue();
        assertTrue(passwordEncoder.matches(code, savedToken.getCodeHash()));
        assertFalse(savedToken.isInvalidated());
        assertEquals(0, savedToken.getFailedAttempts());
    }

    @Test
    @DisplayName("resendVerificationCode works for authenticated unverified user without body")
    void shouldResendForAuthenticatedUnverifiedUserWithoutBody() {
        User user = createUser(false);
        when(tokenRepository.findTopByUser_IdOrderByCreatedAtDesc(user.getId())).thenReturn(Optional.empty());

        EmailVerificationMessageResponseDTO response = service.resendVerificationCode(Optional.of(user), null);

        assertEquals("Verification code has been sent to your email.", response.message());
        verify(emailSender).send(any(EmailMessage.class));
    }

    @Test
    @DisplayName("resendVerificationCode returns idempotent message for already verified authenticated user")
    void shouldNotSendWhenAuthenticatedUserAlreadyVerified() {
        User user = createUser(true);

        EmailVerificationMessageResponseDTO response = service.resendVerificationCode(Optional.of(user), null);

        assertEquals("Email is already verified.", response.message());
        verifyNoInteractions(emailSender, tokenRepository);
    }

    @Test
    @DisplayName("resendVerificationCode rejects mismatched email for authenticated user")
    void shouldRejectMismatchedEmailWhenAuthenticated() {
        User user = createUser(false);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.resendVerificationCode(Optional.of(user), new ResendEmailVerificationRequestDTO("other@example.com"))
        );
        verifyNoInteractions(emailSender);
    }

    @Test
    @DisplayName("resendVerificationCode enforces cooldown and throws TooManyRequestsException with Retry-After")
    void shouldEnforceCooldownOnResend() {
        User user = createUser(false);
        EmailVerificationToken recentToken = new EmailVerificationToken();
        recentToken.setCreatedAt(LocalDateTime.now().minusSeconds(10));

        when(tokenRepository.findTopByUser_IdOrderByCreatedAtDesc(user.getId())).thenReturn(Optional.of(recentToken));

        TooManyRequestsException ex = assertThrows(
                TooManyRequestsException.class,
                () -> service.resendVerificationCode(Optional.of(user), null)
        );
        assertTrue(ex.getRetryAfterSeconds() >= 1);
        verifyNoInteractions(emailSender);
    }

    @Test
    @DisplayName("resendVerificationCode unauthenticated returns generic message without leaking unregistered email")
    void shouldReturnGenericMessageForUnregisteredEmail() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        EmailVerificationMessageResponseDTO response = service.resendVerificationCode(
                Optional.empty(),
                new ResendEmailVerificationRequestDTO("unknown@example.com")
        );

        assertEquals("If the email is registered and unverified, a verification code has been sent.", response.message());
        verifyNoInteractions(emailSender);
    }

    @Test
    @DisplayName("resendVerificationCode unauthenticated requires email")
    void shouldRequireEmailWhenUnauthenticatedOnResend() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.resendVerificationCode(Optional.empty(), null)
        );
    }

    @Test
    @DisplayName("verifyEmail marks user as verified and invalidates token when code matches (unauthenticated)")
    void shouldVerifyEmailWhenUnauthenticatedAndCodeValid() {
        User user = createUser(false);
        EmailVerificationToken token = createActiveToken(user, "654321", LocalDateTime.now().plusMinutes(10));

        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(tokenRepository.findTopByUser_IdAndInvalidatedFalseAndVerifiedAtIsNullOrderByCreatedAtDesc(user.getId()))
                .thenReturn(Optional.of(token));

        EmailVerificationMessageResponseDTO response = service.verifyEmail(
                Optional.empty(),
                new VerifyEmailRequestDTO(user.getEmail(), "654321")
        );

        assertEquals("Email verified successfully.", response.message());
        assertTrue(user.isEmailVerified());
        assertNotNull(user.getEmailVerifiedAt());
        assertTrue(token.isInvalidated());
        assertNotNull(token.getVerifiedAt());
        verify(userRepository).save(user);
        verify(tokenRepository).save(token);
    }

    @Test
    @DisplayName("verifyEmail works for authenticated user without email in payload")
    void shouldVerifyEmailWhenAuthenticatedWithoutEmailInPayload() {
        User user = createUser(false);
        EmailVerificationToken token = createActiveToken(user, "112233", LocalDateTime.now().plusMinutes(10));

        when(tokenRepository.findTopByUser_IdAndInvalidatedFalseAndVerifiedAtIsNullOrderByCreatedAtDesc(user.getId()))
                .thenReturn(Optional.of(token));

        EmailVerificationMessageResponseDTO response = service.verifyEmail(
                Optional.of(user),
                new VerifyEmailRequestDTO(null, "112233")
        );

        assertEquals("Email verified successfully.", response.message());
        assertTrue(user.isEmailVerified());
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("verifyEmail increments failedAttempts and invalidates token after reaching max attempts")
    void shouldIncrementAttemptsAndInvalidateOnMaxAttempts() {
        User user = createUser(false);
        EmailVerificationToken token = createActiveToken(user, "999999", LocalDateTime.now().plusMinutes(10));
        token.setFailedAttempts(4);

        when(tokenRepository.findTopByUser_IdAndInvalidatedFalseAndVerifiedAtIsNullOrderByCreatedAtDesc(user.getId()))
                .thenReturn(Optional.of(token));

        assertThrows(
                InvalidVerificationCodeException.class,
                () -> service.verifyEmail(Optional.of(user), new VerifyEmailRequestDTO(null, "000000"))
        );

        assertEquals(5, token.getFailedAttempts());
        assertTrue(token.isInvalidated());
        assertFalse(user.isEmailVerified());
        verify(tokenRepository).save(token);
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("verifyEmail invalidates expired token and throws InvalidVerificationCodeException")
    void shouldRejectExpiredToken() {
        User user = createUser(false);
        EmailVerificationToken token = createActiveToken(user, "123456", LocalDateTime.now().minusMinutes(1));

        when(tokenRepository.findTopByUser_IdAndInvalidatedFalseAndVerifiedAtIsNullOrderByCreatedAtDesc(user.getId()))
                .thenReturn(Optional.of(token));

        assertThrows(
                InvalidVerificationCodeException.class,
                () -> service.verifyEmail(Optional.of(user), new VerifyEmailRequestDTO(null, "123456"))
        );

        assertTrue(token.isInvalidated());
        assertFalse(user.isEmailVerified());
        verify(tokenRepository).save(token);
    }

    @Test
    @DisplayName("verifyEmail unauthenticated rejects unknown email with generic InvalidVerificationCodeException")
    void shouldRejectUnknownEmailOnVerify() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThrows(
                InvalidVerificationCodeException.class,
                () -> service.verifyEmail(Optional.empty(), new VerifyEmailRequestDTO("missing@example.com", "123456"))
        );
    }

    private User createUser(boolean verified) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setName("Diego");
        user.setEmail("diego@example.com");
        user.setEmailVerified(verified);
        if (verified) {
            user.setEmailVerifiedAt(LocalDateTime.now().minusDays(1));
        }
        return user;
    }

    private EmailVerificationToken createActiveToken(User user, String rawCode, LocalDateTime expiresAt) {
        EmailVerificationToken token = new EmailVerificationToken();
        token.setId(UUID.randomUUID());
        token.setUser(user);
        token.setCodeHash(passwordEncoder.encode(rawCode));
        token.setCodeExpiresAt(expiresAt);
        token.setFailedAttempts(0);
        token.setInvalidated(false);
        return token;
    }
}
