package br.com.diegocosta.openbudget.auth.controller;

import br.com.diegocosta.openbudget.auth.dto.user.UpdateSavingsTargetRequestDTO;
import br.com.diegocosta.openbudget.auth.dto.user.UserRequestDTO;
import br.com.diegocosta.openbudget.auth.dto.user.UserResponseDTO;
import br.com.diegocosta.openbudget.auth.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "Endpoints for user registration and account management")
public class UserController {

    private final UserService userService;

    @Operation(
            summary = "Register a new user",
            description = "Creates a new user profile with encoded password (BCrypt) and dispatches a 6-digit email verification code. The email must be unique across the platform."
    )
    @SecurityRequirements // Public endpoint, registration does not require existing session
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "User created successfully and verification code sent by email.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = UserResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid validation constraints (e.g., password does not meet complexity requirements or invalid email format)."
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Conflict. A user with the provided email already exists."
            ),
            @ApiResponse(
                    responseCode = "503",
                    description = "Email provider temporarily unavailable."
            )
    })
    @PostMapping("/")
    public ResponseEntity<UserResponseDTO> createUser(@Valid @RequestBody UserRequestDTO userRequestDTO) {

        UserResponseDTO userDto = userService.createUser(userRequestDTO);

        return new ResponseEntity<>(userDto, HttpStatus.CREATED);
    }

    @Operation(
            summary = "Update user savings target percentage",
            description = "Updates the authenticated user's target savings percentage (e.g. 50.00 for 50%)."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Savings target percentage successfully updated.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = UserResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid validation constraints (e.g. percentage not between 0 and 100)."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Active session cookie is required."
            )
    })
    @PutMapping("/savings-target/")
    public ResponseEntity<UserResponseDTO> updateSavingsTarget(@Valid @RequestBody UpdateSavingsTargetRequestDTO requestDTO) {
        UserResponseDTO updated = userService.updateSavingsTarget(requestDTO);
        return ResponseEntity.ok(updated);
    }

}
