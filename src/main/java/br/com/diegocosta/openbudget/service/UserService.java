package br.com.diegocosta.openbudget.service;

import br.com.diegocosta.openbudget.dto.user.UserRequestDTO;
import br.com.diegocosta.openbudget.dto.user.UserResponseDTO;
import br.com.diegocosta.openbudget.mapper.UserMapper;
import br.com.diegocosta.openbudget.model.Users;
import br.com.diegocosta.openbudget.repositories.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserMapper userMapper;

    public UserResponseDTO save(UserRequestDTO userRequestDTO) {

        Users user = userMapper.toEntity(userRequestDTO);

        Users userSaved = userRepository.save(user);

        return userMapper.toDTO(userSaved);
    }
}
