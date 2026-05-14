package br.com.diegocosta.openbudget.mapper;

import br.com.diegocosta.openbudget.dto.user.UserRequestDTO;
import br.com.diegocosta.openbudget.dto.user.UserResponseDTO;
import br.com.diegocosta.openbudget.interfaces.IBaseMapper;
import br.com.diegocosta.openbudget.model.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper implements IBaseMapper<User, UserRequestDTO, UserResponseDTO> {

    @Override
    public User toEntity(UserRequestDTO dto) {
        User user = new User();

        user.setName(dto.name());
        user.setEmail(dto.email());
        user.setPassword(dto.password());

        return user;
    }

    @Override
    public UserResponseDTO toDTO(User entity) {
        return new UserResponseDTO(
                entity.getName(),
                entity.getEmail()
        );
    }
}
