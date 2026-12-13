package br.com.diegocosta.openbudget.auth.config;

import br.com.diegocosta.openbudget.auth.mapper.UserMapper;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.repositories.EmailVerificationTokenRepository;
import br.com.diegocosta.openbudget.auth.repositories.PasswordHistoryRepository;
import br.com.diegocosta.openbudget.auth.repositories.RefreshTokenRepository;
import br.com.diegocosta.openbudget.auth.repositories.UserRepository;
import br.com.diegocosta.openbudget.auth.service.AuthService;
import br.com.diegocosta.openbudget.auth.service.EmailVerificationService;
import br.com.diegocosta.openbudget.auth.service.LoginAttemptService;
import br.com.diegocosta.openbudget.auth.service.RefreshTokenService;
import br.com.diegocosta.openbudget.auth.service.UserService;
import br.com.diegocosta.openbudget.common.mail.EmailSender;
import br.com.diegocosta.openbudget.common.ratelimit.RateLimitFilter;
import br.com.diegocosta.openbudget.common.ratelimit.RateLimitProperties;
import br.com.diegocosta.openbudget.common.ratelimit.RateLimitService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SecurityConfigTest {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withPropertyValues(
                    "api.security.token.secret=test-secret",
                    "api.sercurity.token.issuer=openbudget",
                    "api.security.token.acess-token-expiration=3600"
            )
            .withBean(UserRepository.class, () -> mock(UserRepository.class))
            .withBean(PasswordHistoryRepository.class, () -> mock(PasswordHistoryRepository.class))
            .withBean(EmailVerificationTokenRepository.class, () -> mock(EmailVerificationTokenRepository.class))
            .withBean(RefreshTokenRepository.class, () -> mock(RefreshTokenRepository.class))
            .withBean(EmailSender.class, () -> mock(EmailSender.class))
            .withUserConfiguration(
                    SecurityConfig.class,
                    PasswordConfig.class,
                    JwtTokenProvider.class,
                    JwtAuthenticationFilter.class,
                    EmailVerificationFilter.class,
                    RateLimitProperties.class,
                    RateLimitService.class,
                    RateLimitFilter.class,
                    CustomUserDetailsService.class,
                    LoginAttemptService.class,
                    RefreshTokenService.class,
                    EmailVerificationService.class,
                    AuthService.class,
                    UserService.class,
                    UserMapper.class
            );

    @Test
    @DisplayName("Should initialize auth and security beans without circular dependencies")
    void shouldLoadAuthBeansWithoutCircularDependency() {
        contextRunner.run(context -> {
            assertNull(context.getStartupFailure(), () -> "Context failed to start: " + context.getStartupFailure());
            assertNotNull(context.getBean(SecurityFilterChain.class));
            assertNotNull(context.getBean(JwtAuthenticationFilter.class));
            assertNotNull(context.getBean(RateLimitFilter.class));
            assertNotNull(context.getBean(EmailVerificationFilter.class));
            assertNotNull(context.getBean(CustomUserDetailsService.class));
            assertNotNull(context.getBean(LoginAttemptService.class));
            assertNotNull(context.getBean(RefreshTokenService.class));
            assertNotNull(context.getBean(EmailVerificationService.class));
            assertNotNull(context.getBean(AuthService.class));
            assertNotNull(context.getBean(UserService.class));
        });
    }

    @Test
    @DisplayName("Should load user by email directly from repository")
    void shouldLoadUserByUsernameFromRepository() {
        UserRepository userRepository = mock(UserRepository.class);
        User user = new User();
        user.setEmail("diego@example.com");
        when(userRepository.findByEmail("diego@example.com")).thenReturn(Optional.of(user));
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        CustomUserDetailsService service = new CustomUserDetailsService(userRepository);

        UserDetails loaded = service.loadUserByUsername("diego@example.com");
        assertSame(user, loaded);
        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("missing@example.com"));
    }
}
