package com.foodkart.auth_service.controller;

import com.foodkart.auth_service.dto.AuthResponseDTO;
import com.foodkart.auth_service.dto.LoginRequestDTO;
import com.foodkart.auth_service.dto.RegisterRequestDTO;
import com.foodkart.auth_service.dto.UserProfileDTO;
import com.foodkart.auth_service.entity.User;
import com.foodkart.auth_service.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {

    private final AuthService authService;
    private User user;

    @PostMapping("/register")
    public ResponseEntity<String> register(
            @Valid @RequestBody RegisterRequestDTO request) {

        String response = authService.register(
                request.getName(),
                request.getEmail(),
                request.getPassword()
        );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<Void> login(
            @Valid @RequestBody LoginRequestDTO loginRequestDTO) {

        log.info("User trying to login: {}", loginRequestDTO.getEmail());

        AuthResponseDTO response = authService.login(loginRequestDTO);

        ResponseCookie cookie = ResponseCookie
                .from("foodkart_token", response.getToken())
                .httpOnly(true)
                .secure(false) // Local development only; true in production with HTTPS
                .path("/")
                .sameSite("Lax")
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .build();
    }
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {

        ResponseCookie cookie = ResponseCookie
                .from("foodkart_token", "")
                .httpOnly(true)
                .secure(false) // Local development only
                .path("/")
                .sameSite("Lax")
                .maxAge(0)
                .build();

        return ResponseEntity
                .noContent()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .build();
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileDTO> getCurrentUser(
            Authentication authentication) {

        UserProfileDTO user = authService.getCurrentUser(
                authentication.getName()
        );

        return ResponseEntity.ok(user);
    }

    @GetMapping("/test")
    public String test() {
        return "Authenticated user";
    }
}