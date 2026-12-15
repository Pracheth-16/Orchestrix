package com.orchestrix.auth.dto;

import java.util.List;

/** Response for the public introspection endpoint other services MAY call over REST if they want a live check. */
public class TokenValidationResponse {
    private boolean valid;
    private Long userId;
    private String username;
    private List<String> roles;

    public static TokenValidationResponse invalid() {
        TokenValidationResponse r = new TokenValidationResponse();
        r.valid = false;
        return r;
    }

    public static TokenValidationResponse valid(Long userId, String username, List<String> roles) {
        TokenValidationResponse r = new TokenValidationResponse();
        r.valid = true;
        r.userId = userId;
        r.username = username;
        r.roles = roles;
        return r;
    }

    public boolean isValid() {
        return valid;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public List<String> getRoles() {
        return roles;
    }
}
