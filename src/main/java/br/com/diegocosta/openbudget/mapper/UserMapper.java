package br.com.diegocosta.openbudget.mapper;

import br.com.diegocosta.openbudget.dto.user.UserRequestDTO;
import br.com.diegocosta.openbudget.dto.user.UserResponseDTO;
import br.com.diegocosta.openbudget.model.Users;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public Users toEntity(UserRequestDTO userRequestDTO) {

        Users user = new Users();

        user.setName(userRequestDTO.name());
        user.setEmail(userRequestDTO.email());
        user.setPassword(userRequestDTO.password());

        return user;
    }

    public UserResponseDTO toDTO(Users user) {

        return new UserResponseDTO(
                user.getName(),
                user.getEmail()
        );
    }
}
