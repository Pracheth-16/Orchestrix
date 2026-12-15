package com.orchestrix.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Shared JWT configuration. Every service reads the SAME secret (via the
 * JWT_SECRET env var / jwt.secret property) so that a token minted by
 * auth-service can be verified locally, without a network call, by any
 * other service.
 */
@Component
@ConfigurationProperties(prefix = "jwt")
public class JwtProperties {

    /** Base64 or plain secret used to sign/verify HMAC-SHA tokens. Must be identical across services. */
    private String secret = "change-this-shared-secret-change-this-shared-secret";

    /** Token lifetime in milliseconds. Only relevant to auth-service, which issues tokens. */
    private long expirationMs = 3_600_000L; // 1 hour

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    public void setExpirationMs(long expirationMs) {
        this.expirationMs = expirationMs;
    }
}
