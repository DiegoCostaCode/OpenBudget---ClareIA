package br.com.diegocosta.openbudget.auth.service;

import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.repositories.UserRepository;
import br.com.diegocosta.openbudget.common.exception.TooManyRequestsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoginAttemptServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private LoginAttemptService loginAttemptService;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setEmail("diego@example.com");
        user.setName("Diego");
        user.setFailedLoginAttempts(0);
    }

    @Test
    @DisplayName("Should lock account when max failed login attempts is reached")
    void shouldLockAccountOnMaxFailedAttempts() {
        user.setFailedLoginAttempts(4);
        when(userRepository.findByEmail("diego@example.com")).thenReturn(Optional.of(user));

        loginAttemptService.recordFailedAttempt("diego@example.com");

        assertEquals(5, user.getFailedLoginAttempts());
        assertNotNull(user.getLockoutUntil());
        assertTrue(user.getLockoutUntil().isAfter(LocalDateTime.now()));
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Should throw TooManyRequestsException when account is currently locked")
    void shouldThrowTooManyRequestsWhenLocked() {
        user.setFailedLoginAttempts(5);
        user.setLockoutUntil(LocalDateTime.now().plusMinutes(10));
        when(userRepository.findByEmail("diego@example.com")).thenReturn(Optional.of(user));

        TooManyRequestsException ex = assertThrows(
                TooManyRequestsException.class,
                () -> loginAttemptService.checkNotLocked("diego@example.com")
        );

        assertTrue(ex.getRetryAfterSeconds() > 0);
    }

    @Test
    @DisplayName("Should reset counter when previous lockout has expired before recording new failure")
    void shouldResetExpiredLockoutOnNewFailure() {
        user.setFailedLoginAttempts(5);
        user.setLockoutUntil(LocalDateTime.now().minusMinutes(1));
        when(userRepository.findByEmail("diego@example.com")).thenReturn(Optional.of(user));

        loginAttemptService.recordFailedAttempt("diego@example.com");

        assertEquals(1, user.getFailedLoginAttempts());
        assertNull(user.getLockoutUntil());
        verify(userRepository).save(user);
    }

    @Test
    @DisplayName("Should clear failed attempts and lockout on successful login")
    void shouldResetAttemptsOnSuccess() {
        user.setFailedLoginAttempts(3);
        user.setLockoutUntil(LocalDateTime.now().plusMinutes(5));

        loginAttemptService.resetAttempts(user);

        assertEquals(0, user.getFailedLoginAttempts());
        assertNull(user.getLockoutUntil());
        verify(userRepository).save(user);
    }
}
