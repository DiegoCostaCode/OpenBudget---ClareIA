package br.com.diegocosta.openbudget.auth.service;

import br.com.diegocosta.openbudget.auth.dto.user.UpdateSavingsTargetRequestDTO;
import br.com.diegocosta.openbudget.auth.dto.user.UserResponseDTO;
import br.com.diegocosta.openbudget.auth.mapper.UserMapper;
import br.com.diegocosta.openbudget.auth.model.User;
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
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserMapper userMapper;

    @Mock
    private AuthService authService;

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
        UserResponseDTO responseDTO = new UserResponseDTO("Diego", "diego@example.com", new BigDecimal("50.00"));

        when(userMapper.toDTO(user)).thenReturn(responseDTO);

        UserResponseDTO result = userService.updateSavingsTarget(requestDTO);

        assertNotNull(result);
        assertEquals(new BigDecimal("50.00"), user.getSavingsTargetPercentage());
        assertEquals(new BigDecimal("50.00"), result.savingsTargetPercentage());
        verify(userRepository, times(1)).save(user);
    }
}
