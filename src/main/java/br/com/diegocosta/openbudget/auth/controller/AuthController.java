package br.com.diegocosta.openbudget.auth.controller;

import br.com.diegocosta.openbudget.auth.dto.emailverification.*;
import br.com.diegocosta.openbudget.auth.dto.login.LoginRequestDTO;
import br.com.diegocosta.openbudget.auth.dto.passwordreset.*;
import br.com.diegocosta.openbudget.auth.dto.user.UserResponseDTO;
import br.com.diegocosta.openbudget.auth.mapper.UserMapper;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.service.AuthService;
import br.com.diegocosta.openbudget.auth.service.EmailVerificationService;
import br.com.diegocosta.openbudget.auth.service.PasswordResetService;
import br.com.diegocosta.openbudget.common.exception.InvalidRefreshTokenException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Endpoints for authenticating users, managing active sessions, and resetting passwords")
public class AuthController {

    private final AuthService authService;
    private final UserMapper userMapper;
    private final PasswordResetService passwordResetService;
    private final EmailVerificationService emailVerificationService;

    @Operation(
            summary = "Authenticate user",
            description = "Validates user credentials (email and password). If valid, sets HttpOnly cookies 'acessToken' (short-lived JWT) and 'refreshToken' (session cookie by default, or persistent when rememberMe=true)."
    )
    @SecurityRequirements // Public endpoint, no cookie required
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Successfully authenticated. Both 'acessToken' and 'refreshToken' cookies are included in Set-Cookie response headers."
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request payload format or missing required fields."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Invalid credentials (bad email or password)."
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "Too many failed login attempts or IP rate limit exceeded. Check Retry-After header."
            )
    })
    @PostMapping("/")
    public ResponseEntity<Object> login(@Valid @RequestBody LoginRequestDTO loginRequestDTO, HttpServletResponse response){

        AuthService.AuthCookies cookies = authService.login(loginRequestDTO);
        writeAuthCookies(response, cookies);

        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "Refresh session cookies",
            description = "Validates and rotates the HttpOnly 'refreshToken' cookie, issuing a fresh 'acessToken' JWT and a new rotated 'refreshToken' preserving the rememberMe mode. Clears both cookies and returns 401 if invalid, expired, or reused."
    )
    @SecurityRequirements
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Session refreshed. New 'acessToken' and rotated 'refreshToken' cookies are set."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Missing, invalid, expired, or reused refresh token. Existing auth cookies are cleared."
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "Rate limit exceeded. Check Retry-After header."
            )
    })
    @PostMapping("/refresh/")
    public ResponseEntity<Void> refresh(
            @CookieValue(name = "refreshToken", required = false) String refreshToken,
            HttpServletResponse response
    ) {
        try {
            AuthService.AuthCookies cookies = authService.refresh(refreshToken);
            writeAuthCookies(response, cookies);
            return ResponseEntity.ok().build();
        } catch (InvalidRefreshTokenException ex) {
            writeAuthCookies(response, authService.buildClearedCookies());
            throw ex;
        }
    }

    @Operation(
            summary = "Logout user and invalidate session",
            description = "Revokes the active refresh token family server-side (if present) and clears both 'acessToken' and 'refreshToken' cookies by setting Max-Age=0. Idempotent even if cookies are expired or missing."
    )
    @SecurityRequirements
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Session terminated and authentication cookies cleared (Max-Age=0)."
            )
    })
    @PostMapping("/logout/")
    public ResponseEntity<Void> logout(
            @CookieValue(name = "refreshToken", required = false) String refreshToken,
            HttpServletResponse response
    ) {
        AuthService.AuthCookies cleared = authService.logout(refreshToken);
        writeAuthCookies(response, cleared);
        return ResponseEntity.ok().build();
    }

    private void writeAuthCookies(HttpServletResponse response, AuthService.AuthCookies cookies) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookies.accessCookie().toString());
        response.addHeader(HttpHeaders.SET_COOKIE, cookies.refreshCookie().toString());
    }

    @Operation(
            summary = "Get current authenticated user profile",
            description = "Retrieves user details (name and email) for the currently authenticated user identified by the session cookie."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Successfully retrieved current user profile.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = UserResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Authentication cookie is missing or invalid."
            )
    })
    @GetMapping("/")
    public ResponseEntity<Object> me(){

        User user = authService.getAutheticatedUser();

        return ResponseEntity.ok(
                userMapper.toDTO(user)
        );
    }

    @Operation(
            summary = "Check mandatory account information requirements",
            description = "Returns whether the authenticated user has completed all mandatory account requirements (e.g., email verification) and lists any pending requirements."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Successfully retrieved mandatory requirements status.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = RequiredInfoResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Authentication cookie is missing or invalid."
            )
    })
    @GetMapping("/required-info/")
    public ResponseEntity<RequiredInfoResponseDTO> requiredInfo() {
        User user = authService.getAutheticatedUser();
        return ResponseEntity.ok(emailVerificationService.getRequiredInfo(user));
    }

    @Operation(
            summary = "Resend 6-digit email verification code",
            description = "Sends a new 6-digit OTP verification code to the user's email. Works both authenticated (using the active session cookie; body is optional) and unauthenticated (email in request body is required). Subject to resend cooldown and rate limiting."
    )
    @SecurityRequirements
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Verification code dispatched (or generic confirmation when unauthenticated).",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = EmailVerificationMessageResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid email format, missing email when unauthenticated, or email mismatch."
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "Cooldown active or rate limit exceeded. Check Retry-After header."
            ),
            @ApiResponse(
                    responseCode = "503",
                    description = "Email provider temporarily unavailable."
            )
    })
    @PostMapping("/email-verification/resend/")
    public ResponseEntity<EmailVerificationMessageResponseDTO> resendEmailVerification(
            @Valid @RequestBody(required = false) ResendEmailVerificationRequestDTO request
    ) {
        return ResponseEntity.ok(
                emailVerificationService.resendVerificationCode(authService.getOptionalAuthenticatedUser(), request)
        );
    }

    @Operation(
            summary = "Verify email address using 6-digit OTP code",
            description = "Validates the 6-digit verification code sent by email and marks the account email as verified. Works both authenticated (email optional) and unauthenticated (email required)."
    )
    @SecurityRequirements
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Email verified successfully.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = EmailVerificationMessageResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid, expired, or exhausted verification code, or missing email when unauthenticated."
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "Rate limit exceeded. Check Retry-After header."
            )
    })
    @PostMapping("/email-verification/verify/")
    public ResponseEntity<EmailVerificationMessageResponseDTO> verifyEmail(
            @Valid @RequestBody VerifyEmailRequestDTO request
    ) {
        return ResponseEntity.ok(
                emailVerificationService.verifyEmail(authService.getOptionalAuthenticatedUser(), request)
        );
    }

    @Operation(
            summary = "Request password reset code (step 1 of 3)",
            description = "Generates a 6-digit verification code and sends it via email if the account exists. Subject to resend cooldown and rate limiting."
    )
    @SecurityRequirements
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Generic confirmation message returned whether or not the email is registered.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = PasswordResetMessageResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid email format."
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "Cooldown active or rate limit exceeded. Check Retry-After header."
            ),
            @ApiResponse(
                    responseCode = "503",
                    description = "Email provider temporarily unavailable."
            )
    })
    @PostMapping("/forgot-password/")
    public ResponseEntity<PasswordResetMessageResponseDTO> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequestDTO request
    ) {
        return ResponseEntity.ok(passwordResetService.requestPasswordReset(request));
    }

    @Operation(
            summary = "Verify 6-digit password reset code (step 2 of 3)",
            description = "Validates the 6-digit code sent by email. On success, consumes the code and returns a short-lived cryptographic reset token."
    )
    @SecurityRequirements
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Code verified. Use the returned resetToken in POST /auth/reset-password/.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = VerifyResetCodeResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid, expired, or exhausted reset code."
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "Rate limit exceeded. Check Retry-After header."
            )
    })
    @PostMapping("/verify-reset-code/")
    public ResponseEntity<VerifyResetCodeResponseDTO> verifyResetCode(
            @Valid @RequestBody VerifyResetCodeRequestDTO request
    ) {
        return ResponseEntity.ok(passwordResetService.verifyResetCode(request));
    }

    @Operation(
            summary = "Reset account password (step 3 of 3)",
            description = "Updates the user's password using the resetToken issued by POST /auth/verify-reset-code/ and clears any active login lockout."
    )
    @SecurityRequirements
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Password updated successfully.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = PasswordResetMessageResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid/expired reset token or weak password."
            ),
            @ApiResponse(
                    responseCode = "429",
                    description = "Rate limit exceeded. Check Retry-After header."
            )
    })
    @PostMapping("/reset-password/")
    public ResponseEntity<PasswordResetMessageResponseDTO> resetPassword(
            @Valid @RequestBody ResetPasswordRequestDTO request
    ) {
        return ResponseEntity.ok(passwordResetService.resetPassword(request));
    }

}
