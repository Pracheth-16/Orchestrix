package com.orchestrix.auth.service;

import com.orchestrix.auth.domain.UserEntity;
import com.orchestrix.auth.dto.AuthResponse;
import com.orchestrix.auth.dto.LoginRequest;
import com.orchestrix.auth.dto.RegisterRequest;
import com.orchestrix.auth.dto.TokenValidationResponse;
import com.orchestrix.auth.exception.AuthException;
import com.orchestrix.auth.repository.UserRepository;
import com.orchestrix.common.security.JwtTokenProvider;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtTokenProvider jwtTokenProvider) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new AuthException("Username already taken: " + request.getUsername());
        }
        UserEntity user = new UserEntity();
        user.setUsername(request.getUsername());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRoles(Set.of("USER"));
        UserEntity saved = userRepository.save(user);

        String token = jwtTokenProvider.generateToken(saved.getId(), saved.getUsername(), new ArrayList<>(saved.getRoles()));
        return new AuthResponse(token, saved.getId(), saved.getUsername(), saved.getRoles());
    }

    public AuthResponse login(LoginRequest request) {
        UserEntity user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new AuthException("Invalid username or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new AuthException("Invalid username or password");
        }

        String token = jwtTokenProvider.generateToken(user.getId(), user.getUsername(), new ArrayList<>(user.getRoles()));
        return new AuthResponse(token, user.getId(), user.getUsername(), user.getRoles());
    }

    /** Backs the public /api/auth/validate introspection endpoint other services may call synchronously. */
    public TokenValidationResponse validate(String token) {
        if (token == null || !jwtTokenProvider.validateToken(token)) {
            return TokenValidationResponse.invalid();
        }
        Long userId = jwtTokenProvider.getUserId(token);
        String username = jwtTokenProvider.getUsername(token);
        List<String> roles = jwtTokenProvider.getRoles(token);
        return TokenValidationResponse.valid(userId, username, roles);
    }
}
