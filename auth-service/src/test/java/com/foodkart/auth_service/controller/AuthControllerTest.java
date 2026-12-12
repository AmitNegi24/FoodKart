
package com.foodkart.auth_service.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.foodkart.auth_service.dto.AuthResponseDTO;
import com.foodkart.auth_service.dto.LoginRequestDTO;
import com.foodkart.auth_service.dto.RegisterRequestDTO;
import com.foodkart.auth_service.dto.UserProfileDTO;
import com.foodkart.auth_service.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;

    @InjectMocks
    private AuthController authController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;
    private RegisterRequestDTO registerRequestDTO;
    private LoginRequestDTO loginRequestDTO;
    private AuthResponseDTO authResponseDTO;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();

        mockMvc = MockMvcBuilders
                .standaloneSetup(authController)
                .setValidator(validator)
                .build();
        objectMapper = new ObjectMapper();

        registerRequestDTO = RegisterRequestDTO.builder()
                .name("Test User")
                .email("test@example.com")
                .password("password123")
                .build();

        loginRequestDTO = new LoginRequestDTO();
        loginRequestDTO.setEmail("test@example.com");
        loginRequestDTO.setPassword("password123");

        authResponseDTO = new AuthResponseDTO("jwt-token");
    }

    @Test
    void register_success() {
        when(authService.register(any(String.class), any(String.class), any(String.class)))
                .thenReturn("User registered successfully");

        ResponseEntity<String> result = authController.register(registerRequestDTO);

        assertEquals(HttpStatus.CREATED, result.getStatusCode());
        assertEquals("User registered successfully", result.getBody());

        verify(authService, times(1))
                .register("Test User", "test@example.com", "password123");
    }

    @Test
    void register_emailAlreadyExists_throwsException() {
        when(authService.register(any(String.class), any(String.class), any(String.class)))
                .thenThrow(new RuntimeException("Email already registered"));

        assertThrows(RuntimeException.class,
                () -> authController.register(registerRequestDTO));

        verify(authService, times(1))
                .register("Test User", "test@example.com", "password123");
    }

    @Test
    void login_success() {
        when(authService.login(any(LoginRequestDTO.class)))
                .thenReturn(authResponseDTO);

        ResponseEntity<Void> response = authController.login(loginRequestDTO);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNull(response.getBody());

        String setCookie = response.getHeaders()
                .getFirst(HttpHeaders.SET_COOKIE);

        assertNotNull(setCookie);
        assertTrue(setCookie.contains("foodkart_token=jwt-token"));
        assertTrue(setCookie.contains("HttpOnly"));
        assertTrue(setCookie.contains("Path=/"));
        assertTrue(setCookie.contains("SameSite=Lax"));

        verify(authService, times(1)).login(loginRequestDTO);
    }

    @Test
    void login_invalidCredentials_throwsException() {
        when(authService.login(any(LoginRequestDTO.class)))
                .thenThrow(new RuntimeException("Invalid credentials"));

        assertThrows(RuntimeException.class,
                () -> authController.login(loginRequestDTO));

        verify(authService, times(1)).login(loginRequestDTO);
    }

    @Test
    void test_success() {
        String result = authController.test();

        assertEquals("Authenticated user", result);
    }

    @Test
    void register_withMockMvc_success() throws Exception {
        when(authService.register(any(String.class), any(String.class), any(String.class)))
                .thenReturn("User registered successfully");

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequestDTO)))
                .andExpect(status().isCreated());
    }

    @Test
    void login_withMockMvc_success() throws Exception {
        when(authService.login(any(LoginRequestDTO.class)))
                .thenReturn(authResponseDTO);

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequestDTO)))
                .andExpect(status().isOk())
                .andExpect(header().exists(HttpHeaders.SET_COOKIE))
                .andExpect(header().string(
                        HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.containsString("foodkart_token=jwt-token")
                ));
    }
    @Test
    void logout_success() {

        ResponseEntity<Void> response = authController.logout();

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertNull(response.getBody());

        String setCookie = response.getHeaders()
                .getFirst(HttpHeaders.SET_COOKIE);

        assertNotNull(setCookie);

        assertTrue(setCookie.contains("foodkart_token="));
        assertTrue(setCookie.contains("HttpOnly"));
        assertTrue(setCookie.contains("Path=/"));
        assertTrue(setCookie.contains("SameSite=Lax"));
        assertTrue(setCookie.contains("Max-Age=0"));
    }
    @Test
    void getCurrentUser_success() {

        Authentication authentication = mock(Authentication.class);

        when(authentication.getName())
                .thenReturn("test@example.com");

        UserProfileDTO userProfile = UserProfileDTO.builder()
                .id(1L)
                .name("Test User")
                .email("test@example.com")
                .role("CUSTOMER")
                .active(true)
                .build();

        when(authService.getCurrentUser("test@example.com"))
                .thenReturn(userProfile);

        ResponseEntity<UserProfileDTO> response =
                authController.getCurrentUser(authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());

        assertNotNull(response.getBody());

        assertEquals(1L, response.getBody().getId());
        assertEquals("Test User", response.getBody().getName());
        assertEquals("test@example.com", response.getBody().getEmail());
        assertEquals("CUSTOMER", response.getBody().getRole());
        assertTrue(response.getBody().isActive());

        verify(authentication, times(1)).getName();
        verify(authService, times(1))
                .getCurrentUser("test@example.com");
    }
    @Test
    void register_withInvalidEmail_returnsBadRequest() throws Exception {

        RegisterRequestDTO invalidRequest = RegisterRequestDTO.builder()
                .name("Test User")
                .email("invalid-email")
                .password("password123")
                .build();

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());

        verify(authService, never())
                .register(anyString(), anyString(), anyString());
    }
    @Test
    void register_withBlankName_returnsBadRequest() throws Exception {

        RegisterRequestDTO invalidRequest = RegisterRequestDTO.builder()
                .name("")
                .email("test@example.com")
                .password("password123")
                .build();

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());

        verify(authService, never())
                .register(anyString(), anyString(), anyString());
    }
    @Test
    void login_withInvalidEmail_returnsBadRequest() throws Exception {

        LoginRequestDTO invalidRequest = new LoginRequestDTO();
        invalidRequest.setEmail("invalid-email");
        invalidRequest.setPassword("password123");

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest());

        verify(authService, never()).login(any(LoginRequestDTO.class));
    }
    @Test
    void logout_withMockMvc_success() throws Exception {

        mockMvc.perform(post("/auth/logout"))
                .andExpect(status().isNoContent())
                .andExpect(header().exists(HttpHeaders.SET_COOKIE))
                .andExpect(header().string(
                        HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.containsString("foodkart_token=")
                ))
                .andExpect(header().string(
                        HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.containsString("HttpOnly")
                ))
                .andExpect(header().string(
                        HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.containsString("Max-Age=0")
                ));
    }
}
