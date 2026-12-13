package br.com.diegocosta.openbudget.auth.mapper;

import br.com.diegocosta.openbudget.auth.dto.user.UserRequestDTO;
import br.com.diegocosta.openbudget.auth.dto.user.UserResponseDTO;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.common.interfaces.IBaseMapper;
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
                entity.getEmail(),
                entity.getSavingsTargetPercentage(),
                entity.isEmailVerified()
        );
    }
}
