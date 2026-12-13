package br.com.diegocosta.openbudget.auth.service;

import br.com.diegocosta.openbudget.auth.dto.user.UpdateSavingsTargetRequestDTO;
import br.com.diegocosta.openbudget.auth.dto.user.UserRequestDTO;
import br.com.diegocosta.openbudget.auth.dto.user.UserResponseDTO;
import br.com.diegocosta.openbudget.auth.mapper.UserMapper;
import br.com.diegocosta.openbudget.auth.model.PasswordHistory;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.repositories.PasswordHistoryRepository;
import br.com.diegocosta.openbudget.auth.repositories.UserRepository;
import br.com.diegocosta.openbudget.common.exception.ResourceAlreadyExistsException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordHistoryRepository passwordHistoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;

    public User findByEmail(String email) {

        Optional<User> users = userRepository.findByEmail(email);

        return users.orElseThrow(() -> new UsernameNotFoundException("Invalid email or password"));
    }

    @Transactional
    public UserResponseDTO createUser(UserRequestDTO userRequestDTO) {

        if (userRepository.findByEmail(userRequestDTO.email()).isPresent()) {
            throw new ResourceAlreadyExistsException("An account with this email already exists");
        }

        User user = userMapper.toEntity(userRequestDTO);

        String encodedPassword = passwordEncoder.encode(user.getPassword());
        user.setPassword(encodedPassword);

        userRepository.save(user);

        PasswordHistory initialHistory = new PasswordHistory();
        initialHistory.setUser(user);
        initialHistory.setPasswordHash(encodedPassword);
        passwordHistoryRepository.save(initialHistory);

        emailVerificationService.sendInitialVerificationCode(user);

        return userMapper.toDTO(user);
    }

    @Transactional
    public UserResponseDTO updateSavingsTarget(UpdateSavingsTargetRequestDTO requestDTO) {
        User user = authService.getAutheticatedUser();
        user.setSavingsTargetPercentage(requestDTO.savingsTargetPercentage());
        userRepository.save(user);
        return userMapper.toDTO(user);
    }
}
