package com.orchestrix.auth.web;

import com.orchestrix.auth.dto.AuthResponse;
import com.orchestrix.auth.dto.LoginRequest;
import com.orchestrix.auth.dto.RegisterRequest;
import com.orchestrix.auth.dto.TokenValidationResponse;
import com.orchestrix.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    /**
     * Public introspection endpoint: other services validate a JWT LOCALLY
     * via the shared JwtAuthenticationFilter (no network call needed), but
     * this endpoint is exposed per spec for cases where a live, synchronous
     * check against auth-service is preferred (e.g. to catch a revoked user).
     */
    @PostMapping("/validate")
    public ResponseEntity<TokenValidationResponse> validate(@RequestParam("token") String token) {
        return ResponseEntity.ok(authService.validate(token));
    }
}
