package com.orchestrix.workflow.security;

import com.orchestrix.common.security.JwtAuthenticationFilter;
import com.orchestrix.common.security.JwtTokenProvider;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Wires the shared JwtAuthenticationFilter into this service's filter chain.
 * All /api/** endpoints require a valid JWT; only the actuator health
 * endpoint is public (for docker-compose healthchecks).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtTokenProvider jwtTokenProvider;

    public SecurityConfig(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .anyRequest().authenticated())
                // ROOT CAUSE FIX: without this block, Spring Security has no
                // AuthenticationEntryPoint/AccessDeniedHandler configured (no
                // httpBasic/formLogin either), so it falls back to
                // Http403ForbiddenEntryPoint for ANY request that reaches
                // .anyRequest().authenticated() without a valid authenticated
                // principal in the SecurityContext -- that fallback returns a
                // bare 403 with an EMPTY body (response.sendError(403), no
                // JSON), regardless of whether the real problem is "no token",
                // "expired token", or "malformed token". That is exactly the
                // symptom reported: 403, Content-Length 0, no JSON body.
                // Distinguishing "not authenticated" (401) from "authenticated
                // but not allowed" (403) here means a missing/invalid JWT on
                // /api/workflows/{id} or /api/workflows/{id}/submit now comes
                // back as a diagnostic 401 with a JSON body instead of an
                // indistinguishable, silent 403.
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType("application/json");
                            response.getWriter().write(
                                    "{\"status\":401,\"code\":\"UNAUTHENTICATED\",\"message\":\"Missing, invalid, or expired JWT\"}");
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType("application/json");
                            response.getWriter().write(
                                    "{\"status\":403,\"code\":\"ACCESS_DENIED\",\"message\":\"" + accessDeniedException.getMessage() + "\"}");
                        }))
                .addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
