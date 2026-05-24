package br.com.diegocosta.openbudget.controller;

import br.com.diegocosta.openbudget.dto.user.UserRequestDTO;
import br.com.diegocosta.openbudget.dto.user.UserResponseDTO;
import br.com.diegocosta.openbudget.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
public class UserController {

    @Autowired
    private UserService userService;

    @PostMapping("/")
    public ResponseEntity<UserResponseDTO> createUser(@Valid @RequestBody UserRequestDTO userRequestDTO) {

        UserResponseDTO userDto = userService.createUser(userRequestDTO);

        return new ResponseEntity<>(userDto, HttpStatus.CREATED);
    }

}
