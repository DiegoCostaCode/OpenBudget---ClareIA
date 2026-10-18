package br.com.diegocosta.openbudget.auth.controller;

import br.com.diegocosta.openbudget.auth.dto.login.LoginRequestDTO;
import br.com.diegocosta.openbudget.auth.dto.user.UserResponseDTO;
import br.com.diegocosta.openbudget.auth.mapper.UserMapper;
import br.com.diegocosta.openbudget.auth.model.User;
import br.com.diegocosta.openbudget.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@AllArgsConstructor
@Tag(name = "Authentication", description = "Endpoints for authenticating users and managing active sessions")
public class AuthController {

    private final AuthService authService;
    private final UserMapper userMapper;

    @Operation(
            summary = "Authenticate user",
            description = "Validates user credentials (email and password). If valid, sets an HttpOnly cookie named 'acessToken' containing the JWT session token."
    )
    @SecurityRequirements // Public endpoint, no cookie required
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Successfully authenticated. The 'acessToken' cookie is included in the Set-Cookie response header."
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request payload format or missing required fields."
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Invalid credentials (bad email or password)."
            )
    })
    @PostMapping("/")
    public ResponseEntity<Object> login(@Valid @RequestBody LoginRequestDTO loginRequestDTO, HttpServletResponse response){

        ResponseCookie cookies = authService.login(loginRequestDTO);

        response.addHeader(
                HttpHeaders.SET_COOKIE,
                cookies.toString()
        );

        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "Get current authenticated user profile",
            description = "Retrieves user details (name and email) for the currently authenticated user identified by the session cookie."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Successfully retrieved current user profile.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = UserResponseDTO.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized. Authentication cookie is missing or invalid."
            )
    })
    @GetMapping("/")
    public ResponseEntity<Object> me(){

        User user = authService.getAutheticatedUser();

        return ResponseEntity.ok(
                userMapper.toDTO(user)
        );
    }

}
