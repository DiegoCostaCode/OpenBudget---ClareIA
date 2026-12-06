package br.com.diegocosta.openbudget.auth.service;

import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.repositories.UserRepository;
import br.com.diegocosta.openbudget.common.exception.TooManyRequestsException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    private final UserRepository userRepository;

    @Value("${app.security.login.max-failed-attempts:5}")
    private int maxFailedAttempts = 5;

    @Value("${app.security.login.lockout-minutes:15}")
    private long lockoutMinutes = 15;

    public void checkNotLocked(String email) {
        if (email == null || email.isBlank()) {
            return;
        }

        userRepository.findByEmail(email.trim()).ifPresent(user -> {
            LocalDateTime now = LocalDateTime.now();
            if (user.getLockoutUntil() != null && user.getLockoutUntil().isAfter(now)) {
                long retryAfterSeconds = Math.max(1L, Duration.between(now, user.getLockoutUntil()).toSeconds());
                throw new TooManyRequestsException(
                        "Too many failed login attempts. Try again in " + retryAfterSeconds + " seconds.",
                        retryAfterSeconds
                );
            }
        });
    }

    @Transactional
    public void recordFailedAttempt(String email) {
        if (email == null || email.isBlank()) {
            return;
        }

        userRepository.findByEmail(email.trim()).ifPresent(user -> {
            LocalDateTime now = LocalDateTime.now();

            if (user.getLockoutUntil() != null && !user.getLockoutUntil().isAfter(now)) {
                user.setFailedLoginAttempts(0);
                user.setLockoutUntil(null);
            }

            int updatedAttempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(updatedAttempts);

            if (updatedAttempts >= maxFailedAttempts) {
                user.setLockoutUntil(now.plusMinutes(lockoutMinutes));
                log.warn("Account locked for {} minutes due to {} failed login attempts: {}",
                        lockoutMinutes, updatedAttempts, user.getEmail());
            }

            userRepository.save(user);
        });
    }

    @Transactional
    public void resetAttempts(User user) {
        if (user.getFailedLoginAttempts() > 0 || user.getLockoutUntil() != null) {
            user.setFailedLoginAttempts(0);
            user.setLockoutUntil(null);
            userRepository.save(user);
        }
    }
}
