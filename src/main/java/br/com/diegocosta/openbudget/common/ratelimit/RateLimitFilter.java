package br.com.diegocosta.openbudget.common.ratelimit;

import br.com.diegocosta.openbudget.auth.model.User;
import io.github.bucket4j.ConsumptionProbe;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitProperties properties;
    private final RateLimitService rateLimitService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!properties.isEnabled()) {
            return true;
        }
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String path = resolvePath(request);
        return path.equals("/health")
                || path.equals("/health/")
                || path.equals("/error")
                || path.startsWith("/actuator")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        RateLimitTier tier = resolveTier(request);
        String clientKey = resolveClientKey(tier, request);

        ConsumptionProbe probe = rateLimitService.tryConsume(tier, clientKey);

        if (probe.isConsumed()) {
            response.setHeader("X-Rate-Limit-Remaining", String.valueOf(probe.getRemainingTokens()));
            filterChain.doFilter(request, response);
            return;
        }

        long retryAfterSeconds = Math.max(1L, TimeUnit.NANOSECONDS.toSeconds(probe.getNanosToWaitForRefill()) + 1L);
        String message = "Too many requests. Please try again in " + retryAfterSeconds + " seconds.";

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        response.setHeader("X-Rate-Limit-Remaining", "0");
        response.getWriter().write(buildErrorJson(message, request.getRequestURI()));
    }

    private RateLimitTier resolveTier(HttpServletRequest request) {
        String method = request.getMethod();
        String path = resolvePath(request);

        if (HttpMethod.POST.matches(method)) {
            if (path.equals("/users") || path.equals("/users/")) {
                return RateLimitTier.SIGNUP;
            }
            if (path.equals("/auth") || path.equals("/auth/")) {
                return RateLimitTier.LOGIN;
            }
            if (path.equals("/auth/refresh") || path.equals("/auth/refresh/")) {
                return RateLimitTier.TOKEN_REFRESH;
            }
            if (path.startsWith("/auth/forgot-password")) {
                return RateLimitTier.PASSWORD_RESET;
            }
            if (path.startsWith("/auth/verify-reset-code")
                    || path.startsWith("/auth/reset-password")) {
                return RateLimitTier.PASSWORD_RESET_VERIFY;
            }
            if (path.startsWith("/auth/email-verification/resend")) {
                return RateLimitTier.EMAIL_VERIFICATION_SEND;
            }
            if (path.startsWith("/auth/email-verification/verify")) {
                return RateLimitTier.EMAIL_VERIFICATION_VERIFY;
            }
        }

        return RateLimitTier.DEFAULT_API;
    }

    private String resolveClientKey(RateLimitTier tier, HttpServletRequest request) {
        if (tier == RateLimitTier.DEFAULT_API) {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getPrincipal() instanceof User user && user.getId() != null) {
                return "user:" + user.getId();
            }
        }
        return "ip:" + resolveClientIp(request);
    }

    private String resolveClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        return (remoteAddr != null && !remoteAddr.isBlank()) ? remoteAddr : "unknown";
    }

    private String resolvePath(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        if (servletPath != null && !servletPath.isEmpty()) {
            return servletPath;
        }
        String uri = request.getRequestURI();
        return uri != null ? uri : "";
    }

    private String buildErrorJson(String message, String path) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        return """
                {"status":429,"error":"Too Many Requests","message":"%s","timestamp":"%s","path":"%s"}"""
                .formatted(escapeJson(message), timestamp, escapeJson(path != null ? path : ""));
    }

    private String escapeJson(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
