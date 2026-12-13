package br.com.diegocosta.openbudget.auth.config;

import br.com.diegocosta.openbudget.auth.model.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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

@Component
public class EmailVerificationFilter extends OncePerRequestFilter {

    private static final String FORBIDDEN_MESSAGE =
            "Email verification is required to access this resource.";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        String path = resolvePath(request);
        return !isProtectedFinancePath(path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication != null && authentication.getPrincipal() instanceof User user && !user.isEmailVerified()) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(buildErrorJson(request.getRequestURI()));
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isProtectedFinancePath(String path) {
        return matchesPrefix(path, "/transaction")
                || matchesPrefix(path, "/category")
                || matchesPrefix(path, "/recurrence")
                || matchesPrefix(path, "/savings");
    }

    private boolean matchesPrefix(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }

    private String resolvePath(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        if (servletPath != null && !servletPath.isEmpty()) {
            return servletPath;
        }
        String uri = request.getRequestURI();
        return uri != null ? uri : "";
    }

    private String buildErrorJson(String path) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        return """
                {"status":403,"error":"Forbidden","message":"%s","timestamp":"%s","path":"%s"}"""
                .formatted(FORBIDDEN_MESSAGE, timestamp, escapeJson(path != null ? path : ""));
    }

    private String escapeJson(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
