package br.com.diegocosta.openbudget.service;

import br.com.diegocosta.openbudget.dto.user.UserRequestDTO;
import br.com.diegocosta.openbudget.dto.user.UserResponseDTO;
import br.com.diegocosta.openbudget.mapper.UserMapper;
import br.com.diegocosta.openbudget.model.User;
import br.com.diegocosta.openbudget.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public User findByEmail(String email) {

        Optional<User> users = userRepository.findByEmail(email);

        return users.orElseThrow(() -> new UsernameNotFoundException("User" + email + "not found"));
    }

    public UserResponseDTO save(UserRequestDTO userRequestDTO) {

        if (userRepository.findByEmail(userRequestDTO.email()).isPresent()) {
            throw new RuntimeException("User " + userRequestDTO.email() + " already exists");
        }

        User user = userMapper.toEntity(userRequestDTO);

        user.setPassword(passwordEncoder.encode(user.getPassword()));

        User userSaved = userRepository.save(user);

        return userMapper.toDTO(userSaved);
    }
}
