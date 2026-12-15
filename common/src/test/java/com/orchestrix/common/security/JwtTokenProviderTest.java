package com.orchestrix.common.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for JWT issuance/validation shared by every service via the
 * common JwtAuthenticationFilter. Covers: a token signed with the correct
 * secret validates and yields the right claims, a token signed with a
 * different secret is rejected, an expired token is rejected, and a
 * tampered token is rejected.
 */
class JwtTokenProviderTest {

    private JwtTokenProvider provider;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("unit-test-secret-unit-test-secret-32bytes");
        properties.setExpirationMs(3600_000L);
        provider = new JwtTokenProvider(properties);
    }

    @Test
    void validTokenValidatesAndCarriesClaims() {
        String token = provider.generateToken(42L, "kashyap", List.of("USER", "ADMIN"));

        assertTrue(provider.validateToken(token));
        assertEquals(42L, provider.getUserId(token));
        assertEquals("kashyap", provider.getUsername(token));
        assertEquals(List.of("USER", "ADMIN"), provider.getRoles(token));
        assertFalse(provider.isExpired(token));
    }

    @Test
    void tokenSignedWithDifferentSecretIsRejected() {
        String token = provider.generateToken(1L, "alice", List.of("USER"));

        JwtProperties otherProperties = new JwtProperties();
        otherProperties.setSecret("a-completely-different-secret-value-32b");
        JwtTokenProvider otherProvider = new JwtTokenProvider(otherProperties);

        assertFalse(otherProvider.validateToken(token));
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = provider.generateToken(1L, "alice", List.of("USER"));
        // Flip a character in the payload segment to corrupt the signature.
        String[] parts = token.split("\\.");
        String tamperedPayload = new StringBuilder(parts[1]).reverse().toString();
        String tampered = parts[0] + "." + tamperedPayload + "." + parts[2];

        assertFalse(provider.validateToken(tampered));
    }

    @Test
    void malformedTokenIsRejected() {
        assertFalse(provider.validateToken("not-a-jwt-at-all"));
    }

    @Test
    void expiredTokenIsRejected() {
        JwtProperties shortLived = new JwtProperties();
        shortLived.setSecret("unit-test-secret-unit-test-secret-32bytes");
        shortLived.setExpirationMs(-1000L); // already expired the instant it's minted
        JwtTokenProvider shortLivedProvider = new JwtTokenProvider(shortLived);

        String token = shortLivedProvider.generateToken(1L, "bob", List.of("USER"));

        assertFalse(shortLivedProvider.validateToken(token));
    }

    @Test
    void claimsCanBeReadDirectly() {
        String token = provider.generateToken(7L, "carol", List.of("USER"));
        Claims claims = provider.getClaims(token);

        assertEquals("carol", claims.getSubject());
        assertEquals(7, ((Number) claims.get("uid")).longValue());
    }
}
