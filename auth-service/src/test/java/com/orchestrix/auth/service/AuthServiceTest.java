package com.orchestrix.auth.service;

import com.orchestrix.auth.domain.UserEntity;
import com.orchestrix.auth.dto.AuthResponse;
import com.orchestrix.auth.dto.LoginRequest;
import com.orchestrix.auth.dto.RegisterRequest;
import com.orchestrix.auth.dto.TokenValidationResponse;
import com.orchestrix.auth.exception.AuthException;
import com.orchestrix.auth.repository.UserRepository;
import com.orchestrix.common.security.JwtProperties;
import com.orchestrix.common.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private UserRepository userRepository;
    private AuthService authService;
    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void setUp() {
        userRepository = Mockito.mock(UserRepository.class);
        JwtProperties props = new JwtProperties();
        props.setSecret("test-secret-test-secret-test-secret-32b");
        jwtTokenProvider = new JwtTokenProvider(props);
        authService = new AuthService(userRepository, new BCryptPasswordEncoder(), jwtTokenProvider);
    }

    @Test
    void registerHashesPasswordAndReturnsValidToken() {
        when(userRepository.existsByUsername("kashyap")).thenReturn(false);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(invocation -> {
            UserEntity u = invocation.getArgument(0);
            u.setId(1L);
            return u;
        });

        RegisterRequest request = new RegisterRequest();
        request.setUsername("kashyap");
        request.setPassword("hunter2pass");

        AuthResponse response = authService.register(request);

        assertEquals("kashyap", response.getUsername());
        assertTrue(jwtTokenProvider.validateToken(response.getToken()));
        assertEquals(1L, jwtTokenProvider.getUserId(response.getToken()));
    }

    @Test
    void registerRejectsDuplicateUsername() {
        when(userRepository.existsByUsername("kashyap")).thenReturn(true);

        RegisterRequest request = new RegisterRequest();
        request.setUsername("kashyap");
        request.setPassword("hunter2pass");

        assertThrows(AuthException.class, () -> authService.register(request));
    }

    @Test
    void loginWithWrongPasswordFails() {
        UserEntity existing = new UserEntity();
        existing.setId(5L);
        existing.setUsername("kashyap");
        existing.setPasswordHash(new BCryptPasswordEncoder().encode("correct-password"));
        when(userRepository.findByUsername("kashyap")).thenReturn(Optional.of(existing));

        LoginRequest request = new LoginRequest();
        request.setUsername("kashyap");
        request.setPassword("wrong-password");

        assertThrows(AuthException.class, () -> authService.login(request));
    }

    @Test
    void loginWithCorrectPasswordReturnsToken() {
        UserEntity existing = new UserEntity();
        existing.setId(5L);
        existing.setUsername("kashyap");
        existing.setPasswordHash(new BCryptPasswordEncoder().encode("correct-password"));
        when(userRepository.findByUsername("kashyap")).thenReturn(Optional.of(existing));

        LoginRequest request = new LoginRequest();
        request.setUsername("kashyap");
        request.setPassword("correct-password");

        AuthResponse response = authService.login(request);
        assertTrue(jwtTokenProvider.validateToken(response.getToken()));
    }

    @Test
    void validateReturnsInvalidForGarbageToken() {
        TokenValidationResponse response = authService.validate("garbage");
        assertTrue(!response.isValid());
    }
}
