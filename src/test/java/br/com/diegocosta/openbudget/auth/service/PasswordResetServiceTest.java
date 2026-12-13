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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordResetTokenRepository tokenRepository;

    @Mock
    private PasswordHistoryRepository passwordHistoryRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private EmailSender emailSender;

    @Mock
    private LoginAttemptService loginAttemptService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @InjectMocks
    private PasswordResetService passwordResetService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(UUID.randomUUID());
        user.setName("Diego Costa");
        user.setEmail("diego@example.com");
        user.setPassword("old-hash");
    }

    @Test
    @DisplayName("Step 1: returns generic message without sending email when account does not exist")
    void shouldReturnGenericMessageForUnknownEmail() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        PasswordResetMessageResponseDTO response = passwordResetService.requestPasswordReset(
                new ForgotPasswordRequestDTO("unknown@example.com")
        );

        assertNotNull(response.message());
        verify(tokenRepository, never()).save(any());
        verify(emailSender, never()).send(any());
    }

    @Test
    @DisplayName("Step 1: generates 6-digit code, saves hashed token, invalidates old tokens, and sends email")
    void shouldGenerateSixDigitCodeAndSendEmail() {
        when(userRepository.findByEmail("diego@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.findTopByUser_IdOrderByCreatedAtDesc(user.getId())).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "bcrypt:" + inv.getArgument(0));

        PasswordResetMessageResponseDTO response = passwordResetService.requestPasswordReset(
                new ForgotPasswordRequestDTO("diego@example.com")
        );

        assertNotNull(response.message());
        verify(tokenRepository).invalidateActiveTokensByUserId(user.getId());

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepository).save(tokenCaptor.capture());
        PasswordResetToken saved = tokenCaptor.getValue();
        assertTrue(saved.getCodeHash().startsWith("bcrypt:"));
        String rawCode = saved.getCodeHash().substring("bcrypt:".length());
        assertTrue(rawCode.matches("^\\d{6}$"), "Expected 6-digit code but got: " + rawCode);

        ArgumentCaptor<EmailMessage> emailCaptor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailSender).send(emailCaptor.capture());
        EmailMessage sentEmail = emailCaptor.getValue();
        assertEquals("diego@example.com", sentEmail.toEmail());
        assertEquals("Diego Costa", sentEmail.toName());
        assertEquals(EmailTemplate.PASSWORD_RESET, sentEmail.template());
        assertEquals("Diego Costa", sentEmail.params().get("name"));
        assertEquals(rawCode, sentEmail.params().get("code"));
        assertEquals(15L, sentEmail.params().get("ttlMinutes"));
    }

    @Test
    @DisplayName("Step 1: handles null user name safely when building template params")
    void shouldHandleNullUserNameInTemplateParams() {
        user.setName(null);
        when(userRepository.findByEmail("diego@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.findTopByUser_IdOrderByCreatedAtDesc(user.getId())).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenAnswer(inv -> "bcrypt:" + inv.getArgument(0));

        passwordResetService.requestPasswordReset(new ForgotPasswordRequestDTO("diego@example.com"));

        ArgumentCaptor<EmailMessage> emailCaptor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailSender).send(emailCaptor.capture());
        EmailMessage sentEmail = emailCaptor.getValue();
        assertEquals(EmailTemplate.PASSWORD_RESET, sentEmail.template());
        assertEquals("", sentEmail.params().get("name"));
        assertNotNull(sentEmail.params().get("code"));
        assertEquals(15L, sentEmail.params().get("ttlMinutes"));
    }

    @Test
    @DisplayName("Step 1: enforces resend cooldown and throws TooManyRequestsException")
    void shouldEnforceResendCooldown() {
        PasswordResetToken recent = new PasswordResetToken();
        recent.setCreatedAt(LocalDateTime.now().minusSeconds(10));

        when(userRepository.findByEmail("diego@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.findTopByUser_IdOrderByCreatedAtDesc(user.getId())).thenReturn(Optional.of(recent));

        TooManyRequestsException ex = assertThrows(
                TooManyRequestsException.class,
                () -> passwordResetService.requestPasswordReset(new ForgotPasswordRequestDTO("diego@example.com"))
        );

        assertTrue(ex.getRetryAfterSeconds() > 0);
        verify(emailSender, never()).send(any());
    }

    @Test
    @DisplayName("Step 2: verifies 6-digit code and returns strong reset token")
    void shouldVerifyCodeAndIssueResetToken() {
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setCodeHash("encoded-123456");
        token.setCodeExpiresAt(LocalDateTime.now().plusMinutes(10));
        token.setFailedAttempts(0);

        when(userRepository.findByEmail("diego@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.findTopByUser_IdAndInvalidatedFalseAndUsedAtIsNullAndVerifiedAtIsNullOrderByCreatedAtDesc(user.getId()))
                .thenReturn(Optional.of(token));
        when(passwordEncoder.matches("123456", "encoded-123456")).thenReturn(true);

        VerifyResetCodeResponseDTO response = passwordResetService.verifyResetCode(
                new VerifyResetCodeRequestDTO("diego@example.com", "123456")
        );

        assertNotNull(response.resetToken());
        assertTrue(response.resetToken().length() >= 32);
        assertEquals(600L, response.expiresInSeconds());
        assertNotNull(token.getVerifiedAt());
        assertEquals(PasswordResetService.sha256Hex(response.resetToken()), token.getResetTokenHash());
        assertNotNull(token.getResetTokenExpiresAt());
        verify(tokenRepository).save(token);
    }

    @Test
    @DisplayName("Step 2: increments failed attempts and invalidates token after reaching max attempts")
    void shouldInvalidateCodeAfterMaxFailedAttempts() {
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setCodeHash("encoded-123456");
        token.setCodeExpiresAt(LocalDateTime.now().plusMinutes(10));
        token.setFailedAttempts(4);

        when(userRepository.findByEmail("diego@example.com")).thenReturn(Optional.of(user));
        when(tokenRepository.findTopByUser_IdAndInvalidatedFalseAndUsedAtIsNullAndVerifiedAtIsNullOrderByCreatedAtDesc(user.getId()))
                .thenReturn(Optional.of(token));
        when(passwordEncoder.matches("999999", "encoded-123456")).thenReturn(false);

        assertThrows(
                InvalidResetCodeException.class,
                () -> passwordResetService.verifyResetCode(new VerifyResetCodeRequestDTO("diego@example.com", "999999"))
        );

        assertEquals(5, token.getFailedAttempts());
        assertTrue(token.isInvalidated());
        verify(tokenRepository).save(token);
    }

    @Test
    @DisplayName("Step 2: executes dummy hash comparison for unknown email to mitigate timing attacks")
    void shouldPerformDummyHashCheckWhenEmailDoesNotExist() {
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThrows(
                InvalidResetCodeException.class,
                () -> passwordResetService.verifyResetCode(new VerifyResetCodeRequestDTO("missing@example.com", "123456"))
        );

        verify(passwordEncoder).matches(eq("123456"), anyString());
    }

    @Test
    @DisplayName("Step 3: updates password, clears login lockout, and marks token used")
    void shouldResetPasswordAndClearLoginLockout() {
        String rawResetToken = "strong-random-token-value";
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setVerifiedAt(LocalDateTime.now().minusMinutes(1));
        token.setResetTokenHash(PasswordResetService.sha256Hex(rawResetToken));
        token.setResetTokenExpiresAt(LocalDateTime.now().plusMinutes(9));
        token.setInvalidated(false);

        when(tokenRepository.findByResetTokenHash(PasswordResetService.sha256Hex(rawResetToken)))
                .thenReturn(Optional.of(token));
        when(passwordEncoder.matches("NewStrong123", "old-hash")).thenReturn(false);
        when(passwordHistoryRepository.findAllByUser_IdOrderByCreatedAtDesc(user.getId())).thenReturn(List.of());
        when(passwordEncoder.encode("NewStrong123")).thenReturn("new-bcrypt-hash");

        PasswordResetMessageResponseDTO response = passwordResetService.resetPassword(
                new ResetPasswordRequestDTO(rawResetToken, "NewStrong123")
        );

        assertEquals("Password has been reset successfully.", response.message());
        assertEquals("new-bcrypt-hash", user.getPassword());
        assertNotNull(token.getUsedAt());
        assertTrue(token.isInvalidated());
        verify(userRepository).save(user);
        verify(passwordHistoryRepository).save(argThat(h ->
                h.getUser() == user && "new-bcrypt-hash".equals(h.getPasswordHash())
        ));
        verify(loginAttemptService).resetAttempts(user);
        verify(refreshTokenService).revokeAllForUser(user.getId());
        verify(tokenRepository).save(token);
    }

    @Test
    @DisplayName("Step 3: rejects previously used password with generic message without revealing reuse")
    void shouldRejectPreviouslyUsedPasswordWithoutReuseFeedback() {
        String rawResetToken = "strong-random-token-value";
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setVerifiedAt(LocalDateTime.now().minusMinutes(1));
        token.setResetTokenHash(PasswordResetService.sha256Hex(rawResetToken));
        token.setResetTokenExpiresAt(LocalDateTime.now().plusMinutes(9));
        token.setInvalidated(false);

        PasswordHistory oldEntry = new PasswordHistory();
        oldEntry.setUser(user);
        oldEntry.setPasswordHash("very-old-hash");

        when(tokenRepository.findByResetTokenHash(PasswordResetService.sha256Hex(rawResetToken)))
                .thenReturn(Optional.of(token));
        when(passwordEncoder.matches("ReusedPass1", "old-hash")).thenReturn(false);
        when(passwordHistoryRepository.findAllByUser_IdOrderByCreatedAtDesc(user.getId()))
                .thenReturn(List.of(oldEntry));
        when(passwordEncoder.matches("ReusedPass1", "very-old-hash")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> passwordResetService.resetPassword(new ResetPasswordRequestDTO(rawResetToken, "ReusedPass1"))
        );

        assertEquals("Password does not meet security requirements", ex.getMessage());
        assertFalse(ex.getMessage().toLowerCase().contains("used"));
        assertFalse(ex.getMessage().toLowerCase().contains("previous"));
        assertFalse(token.isInvalidated());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Step 3: rejects expired reset token")
    void shouldRejectExpiredResetToken() {
        String rawResetToken = "expired-token";
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setVerifiedAt(LocalDateTime.now().minusMinutes(15));
        token.setResetTokenHash(PasswordResetService.sha256Hex(rawResetToken));
        token.setResetTokenExpiresAt(LocalDateTime.now().minusMinutes(1));

        when(tokenRepository.findByResetTokenHash(PasswordResetService.sha256Hex(rawResetToken)))
                .thenReturn(Optional.of(token));

        assertThrows(
                InvalidResetCodeException.class,
                () -> passwordResetService.resetPassword(new ResetPasswordRequestDTO(rawResetToken, "NewStrong123"))
        );

        verify(userRepository, never()).save(any());
    }
}
