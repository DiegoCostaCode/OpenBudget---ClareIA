package br.com.diegocosta.openbudget.auth.service;

import br.com.diegocosta.openbudget.auth.dto.user.UpdateSavingsTargetRequestDTO;
import br.com.diegocosta.openbudget.auth.dto.user.UserRequestDTO;
import br.com.diegocosta.openbudget.auth.dto.user.UserResponseDTO;
import br.com.diegocosta.openbudget.auth.mapper.UserMapper;
import br.com.diegocosta.openbudget.auth.model.PasswordHistory;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.repositories.PasswordHistoryRepository;
import br.com.diegocosta.openbudget.auth.repositories.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordHistoryRepository passwordHistoryRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserMapper userMapper;

    @Mock
    private AuthService authService;

    @Mock
    private EmailVerificationService emailVerificationService;

    @InjectMocks
    private UserService userService;

    @Test
    @DisplayName("Should successfully update user savings target percentage")
    void shouldUpdateSavingsTargetPercentage() {
        User user = new User();
        user.setName("Diego");
        user.setEmail("diego@example.com");

        when(authService.getAutheticatedUser()).thenReturn(user);

        UpdateSavingsTargetRequestDTO requestDTO = new UpdateSavingsTargetRequestDTO(new BigDecimal("50.00"));
        UserResponseDTO responseDTO = new UserResponseDTO("Diego", "diego@example.com", new BigDecimal("50.00"), true);

        when(userMapper.toDTO(user)).thenReturn(responseDTO);

        UserResponseDTO result = userService.updateSavingsTarget(requestDTO);

        assertNotNull(result);
        assertEquals(new BigDecimal("50.00"), user.getSavingsTargetPercentage());
        assertEquals(new BigDecimal("50.00"), result.savingsTargetPercentage());
        verify(userRepository, times(1)).save(user);
    }

    @Test
    @DisplayName("Should record initial password hash in password history upon account creation")
    void shouldSaveInitialPasswordHistoryOnCreateUser() {
        UserRequestDTO requestDTO = new UserRequestDTO("Diego", "diego@example.com", "StrongPass1");
        User user = new User();
        user.setName("Diego");
        user.setEmail("diego@example.com");
        user.setPassword("StrongPass1");

        when(userRepository.findByEmail("diego@example.com")).thenReturn(java.util.Optional.empty());
        when(userMapper.toEntity(requestDTO)).thenReturn(user);
        when(passwordEncoder.encode("StrongPass1")).thenReturn("bcrypt-initial-hash");
        when(userMapper.toDTO(user)).thenReturn(new UserResponseDTO("Diego", "diego@example.com", null, false));

        userService.createUser(requestDTO);

        verify(userRepository).save(user);
        verify(passwordHistoryRepository).save(argThat(history ->
                history.getUser() == user && "bcrypt-initial-hash".equals(history.getPasswordHash())
        ));
        verify(emailVerificationService).sendInitialVerificationCode(user);
    }
}
