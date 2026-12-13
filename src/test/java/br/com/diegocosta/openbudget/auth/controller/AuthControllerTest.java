package br.com.diegocosta.openbudget.auth.controller;

import br.com.diegocosta.openbudget.auth.dto.emailverification.*;
import br.com.diegocosta.openbudget.auth.dto.login.LoginRequestDTO;
import br.com.diegocosta.openbudget.auth.dto.passwordreset.*;
import br.com.diegocosta.openbudget.auth.mapper.UserMapper;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.service.AuthService;
import br.com.diegocosta.openbudget.auth.service.EmailVerificationService;
import br.com.diegocosta.openbudget.auth.service.PasswordResetService;
import br.com.diegocosta.openbudget.common.exception.GlobalExceptionHandler;
import br.com.diegocosta.openbudget.common.exception.InvalidRefreshTokenException;
import br.com.diegocosta.openbudget.common.exception.InvalidResetCodeException;
import br.com.diegocosta.openbudget.common.exception.InvalidVerificationCodeException;
import br.com.diegocosta.openbudget.common.exception.TooManyRequestsException;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;

    @Mock
    private UserMapper userMapper;

    @Mock
    private PasswordResetService passwordResetService;

    @Mock
    private EmailVerificationService emailVerificationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        AuthController controller = new AuthController(
                authService,
                userMapper,
                passwordResetService,
                emailVerificationService
        );
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /auth/forgot-password/ returns 200 with confirmation message")
    void shouldReturn200OnForgotPassword() throws Exception {
        when(passwordResetService.requestPasswordReset(any(ForgotPasswordRequestDTO.class)))
                .thenReturn(new PasswordResetMessageResponseDTO("If the email is registered, a verification code has been sent."));

        mockMvc.perform(post("/auth/forgot-password/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"diego@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("If the email is registered, a verification code has been sent."));
    }

    @Test
    @DisplayName("POST /auth/forgot-password/ returns 429 with Retry-After header when cooldown is active")
    void shouldReturn429OnCooldown() throws Exception {
        when(passwordResetService.requestPasswordReset(any(ForgotPasswordRequestDTO.class)))
                .thenThrow(new TooManyRequestsException("Please wait 45 seconds before requesting a new reset code.", 45));

        mockMvc.perform(post("/auth/forgot-password/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"diego@example.com\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "45"))
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    @DisplayName("POST /auth/verify-reset-code/ validates 6-digit format and returns 400 for bad code format")
    void shouldRejectNonSixDigitCode() throws Exception {
        mockMvc.perform(post("/auth/verify-reset-code/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"diego@example.com\",\"code\":\"12ab\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("POST /auth/verify-reset-code/ returns 200 with resetToken when valid")
    void shouldReturnResetTokenOnValidCode() throws Exception {
        when(passwordResetService.verifyResetCode(any(VerifyResetCodeRequestDTO.class)))
                .thenReturn(new VerifyResetCodeResponseDTO("tok_abc123", 600));

        mockMvc.perform(post("/auth/verify-reset-code/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"diego@example.com\",\"code\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resetToken").value("tok_abc123"))
                .andExpect(jsonPath("$.expiresInSeconds").value(600));
    }

    @Test
    @DisplayName("POST /auth/reset-password/ returns 400 when resetToken is invalid")
    void shouldReturn400WhenResetTokenInvalid() throws Exception {
        when(passwordResetService.resetPassword(any(ResetPasswordRequestDTO.class)))
                .thenThrow(new InvalidResetCodeException("Invalid or expired reset token"));

        mockMvc.perform(post("/auth/reset-password/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resetToken\":\"bad-token\",\"newPassword\":\"NewStrong123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid or expired reset token"));
    }

    @Test
    @DisplayName("POST /auth/reset-password/ returns 200 when password is updated")
    void shouldReturn200OnPasswordReset() throws Exception {
        when(passwordResetService.resetPassword(any(ResetPasswordRequestDTO.class)))
                .thenReturn(new PasswordResetMessageResponseDTO("Password has been reset successfully."));

        mockMvc.perform(post("/auth/reset-password/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resetToken\":\"valid-token\",\"newPassword\":\"NewStrong123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Password has been reset successfully."));
    }

    @Test
    @DisplayName("GET /auth/required-info/ returns pending EMAIL_VERIFICATION for unverified authenticated user")
    void shouldReturnPendingRequirementsForUnverifiedUser() throws Exception {
        User user = new User();
        user.setEmail("legacy@example.com");
        user.setEmailVerified(false);

        when(authService.getAutheticatedUser()).thenReturn(user);
        when(emailVerificationService.getRequiredInfo(user))
                .thenReturn(new RequiredInfoResponseDTO(false, false, List.of(RequiredAccountInfo.EMAIL_VERIFICATION)));

        mockMvc.perform(get("/auth/required-info/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(false))
                .andExpect(jsonPath("$.emailVerified").value(false))
                .andExpect(jsonPath("$.pendingRequirements[0]").value("EMAIL_VERIFICATION"));
    }

    @Test
    @DisplayName("GET /auth/required-info/ returns 401 when unauthenticated")
    void shouldReturn401OnRequiredInfoWhenUnauthenticated() throws Exception {
        when(authService.getAutheticatedUser()).thenThrow(new BadCredentialsException("Authentication required"));

        mockMvc.perform(get("/auth/required-info/"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("POST /auth/email-verification/resend/ returns 200 without body when authenticated")
    void shouldResendVerificationWithoutBodyWhenAuthenticated() throws Exception {
        User user = new User();
        user.setEmail("legacy@example.com");
        when(authService.getOptionalAuthenticatedUser()).thenReturn(Optional.of(user));
        when(emailVerificationService.resendVerificationCode(any(), any()))
                .thenReturn(new EmailVerificationMessageResponseDTO("Verification code has been sent to your email."));

        mockMvc.perform(post("/auth/email-verification/resend/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Verification code has been sent to your email."));
    }

    @Test
    @DisplayName("POST /auth/email-verification/resend/ returns 429 with Retry-After on cooldown")
    void shouldReturn429OnEmailVerificationResendCooldown() throws Exception {
        when(authService.getOptionalAuthenticatedUser()).thenReturn(Optional.empty());
        when(emailVerificationService.resendVerificationCode(any(), any()))
                .thenThrow(new TooManyRequestsException("Please wait 30 seconds before requesting a new verification code.", 30));

        mockMvc.perform(post("/auth/email-verification/resend/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"diego@example.com\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "30"))
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    @DisplayName("POST /auth/email-verification/verify/ rejects non-6-digit code with 400")
    void shouldRejectInvalidEmailVerificationCodeFormat() throws Exception {
        mockMvc.perform(post("/auth/email-verification/verify/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"diego@example.com\",\"code\":\"12ab\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("POST /auth/email-verification/verify/ returns 400 when verification code is invalid")
    void shouldReturn400WhenEmailVerificationCodeIsInvalid() throws Exception {
        when(authService.getOptionalAuthenticatedUser()).thenReturn(Optional.empty());
        when(emailVerificationService.verifyEmail(any(), any()))
                .thenThrow(new InvalidVerificationCodeException("Invalid or expired verification code"));

        mockMvc.perform(post("/auth/email-verification/verify/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"diego@example.com\",\"code\":\"123456\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid or expired verification code"));
    }

    @Test
    @DisplayName("POST /auth/email-verification/verify/ returns 200 when code is valid")
    void shouldReturn200WhenEmailVerificationSucceeds() throws Exception {
        when(authService.getOptionalAuthenticatedUser()).thenReturn(Optional.empty());
        when(emailVerificationService.verifyEmail(any(), any()))
                .thenReturn(new EmailVerificationMessageResponseDTO("Email verified successfully."));

        mockMvc.perform(post("/auth/email-verification/verify/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"diego@example.com\",\"code\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Email verified successfully."));
    }

    @Test
    @DisplayName("POST /auth/ sets both acessToken and refreshToken cookies with rememberMe support")
    void shouldSetAccessAndRefreshCookiesOnLogin() throws Exception {
        AuthService.AuthCookies cookies = new AuthService.AuthCookies(
                ResponseCookie.from("acessToken", "jwt-123").httpOnly(true).path("/").maxAge(900).build(),
                ResponseCookie.from("refreshToken", "ref-123").httpOnly(true).path("/").maxAge(1209600).build()
        );
        when(authService.login(any(LoginRequestDTO.class))).thenReturn(cookies);

        mockMvc.perform(post("/auth/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"diego@example.com\",\"password\":\"Strong123\",\"rememberMe\":true}"))
                .andExpect(status().isOk())
                .andExpect(header().stringValues(HttpHeaders.SET_COOKIE,
                        cookies.accessCookie().toString(),
                        cookies.refreshCookie().toString()));
    }

    @Test
    @DisplayName("POST /auth/refresh/ rotates cookies and returns 200 when refreshToken cookie is valid")
    void shouldRotateCookiesOnValidRefresh() throws Exception {
        AuthService.AuthCookies rotated = new AuthService.AuthCookies(
                ResponseCookie.from("acessToken", "jwt-new").httpOnly(true).path("/").maxAge(900).build(),
                ResponseCookie.from("refreshToken", "ref-new").httpOnly(true).path("/").build()
        );
        when(authService.refresh("ref-old")).thenReturn(rotated);

        mockMvc.perform(post("/auth/refresh/")
                        .cookie(new Cookie("refreshToken", "ref-old")))
                .andExpect(status().isOk())
                .andExpect(header().stringValues(HttpHeaders.SET_COOKIE,
                        rotated.accessCookie().toString(),
                        rotated.refreshCookie().toString()));
    }

    @Test
    @DisplayName("POST /auth/refresh/ returns 401 and clears cookies when refresh token is invalid")
    void shouldClearCookiesAndReturn401OnInvalidRefresh() throws Exception {
        AuthService.AuthCookies cleared = new AuthService.AuthCookies(
                ResponseCookie.from("acessToken", "").httpOnly(true).path("/").maxAge(0).build(),
                ResponseCookie.from("refreshToken", "").httpOnly(true).path("/").maxAge(0).build()
        );
        when(authService.refresh("bad-token")).thenThrow(new InvalidRefreshTokenException("Invalid or expired refresh token"));
        when(authService.buildClearedCookies()).thenReturn(cleared);

        mockMvc.perform(post("/auth/refresh/")
                        .cookie(new Cookie("refreshToken", "bad-token")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid or expired refresh token"))
                .andExpect(cookie().value("acessToken", ""))
                .andExpect(cookie().maxAge("acessToken", 0))
                .andExpect(cookie().value("refreshToken", ""))
                .andExpect(cookie().maxAge("refreshToken", 0));
    }

    @Test
    @DisplayName("POST /auth/logout/ revokes session and clears both auth cookies with Max-Age=0")
    void shouldRevokeSessionAndClearCookiesOnLogout() throws Exception {
        AuthService.AuthCookies cleared = new AuthService.AuthCookies(
                ResponseCookie.from("acessToken", "").httpOnly(true).path("/").maxAge(0).build(),
                ResponseCookie.from("refreshToken", "").httpOnly(true).path("/").maxAge(0).build()
        );
        when(authService.logout("ref-active")).thenReturn(cleared);

        mockMvc.perform(post("/auth/logout/")
                        .cookie(new Cookie("refreshToken", "ref-active")))
                .andExpect(status().isOk())
                .andExpect(cookie().value("acessToken", ""))
                .andExpect(cookie().maxAge("acessToken", 0))
                .andExpect(cookie().value("refreshToken", ""))
                .andExpect(cookie().maxAge("refreshToken", 0));
    }
}
