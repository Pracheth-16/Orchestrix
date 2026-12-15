package com.orchestrix.common.security;

import com.orchestrix.common.logging.CorrelationIdUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Shared Spring Security filter used by EVERY service to validate the JWT on
 * incoming synchronous REST calls. It verifies the token's signature and
 * expiry locally (via {@link JwtTokenProvider}) and, if valid, populates the
 * SecurityContext with the user id (as principal) and roles (as authorities)
 * extracted from the token's claims -- no call back to auth-service needed.
 *
 * Each service wires this filter into its own SecurityFilterChain
 * (see each service's SecurityConfig class).
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    // TEMPORARY DEBUG LOGGER -- added solely to trace the /api/workflows/{id} 403
    // investigation. Safe to remove once root cause is confirmed from the logs.
    private static final Logger TEMP_DEBUG_LOG = LoggerFactory.getLogger("TEMP_DEBUG.JwtAuthenticationFilter");

    public static final String HEADER = "Authorization";
    public static final String PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                     HttpServletResponse response,
                                     FilterChain filterChain) throws ServletException, IOException {
        // TEMPORARY DEBUG: unconditional marker that this filter instance was
        // actually invoked for this request, logged BEFORE anything else runs.
        // If this line is missing entirely for a given request in the logs,
        // the filter itself never executed for that request (e.g. it was
        // matched by a different chain, short-circuited earlier, or the
        // request never reached this JVM/service at all).
        TEMP_DEBUG_LOG.info(">>> ENTER JwtAuthenticationFilter method={} uri={} queryString={}",
                request.getMethod(), request.getRequestURI(), request.getQueryString());

        String rawHeader = request.getHeader(HEADER);
        String token = resolveToken(request);
        boolean tokenValid = token != null && jwtTokenProvider.validateToken(token);

        // TEMPORARY DEBUG: the 5 data points requested for side-by-side
        // comparison between the working (/api/workflows) and failing
        // (/api/workflows/{id}) requests: raw Authorization header, the
        // extracted bearer token, the validateToken() result, and (further
        // below) what ends up in the SecurityContext. rawHeader is logged
        // in full deliberately for this investigation -- remove/redact
        // before this ever ships anywhere near production.
        TEMP_DEBUG_LOG.info("uri={} rawAuthorizationHeader=[{}] extractedToken=[{}] validateTokenResult={}",
                request.getRequestURI(), rawHeader, token, tokenValid);

        if (tokenValid) {
            Long userId = jwtTokenProvider.getUserId(token);
            List<String> roles = jwtTokenProvider.getRoles(token);
            List<GrantedAuthority> authorities = roles == null ? List.of() : roles.stream()
                    .map(SimpleGrantedAuthority::new)
                    .collect(Collectors.toList());

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userId, null, authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }

        // TEMPORARY DEBUG: read the SecurityContext back out (not the local
        // variable -- the actual holder) immediately before handing off to
        // the rest of the chain (AuthorizationFilter runs after this).
        TEMP_DEBUG_LOG.info("uri={} SecurityContextHolder.getContext().getAuthentication()={}",
                request.getRequestURI(), SecurityContextHolder.getContext().getAuthentication());

        // Correlation id propagation: reuse an inbound header if present, else mint a new one.
        // This lets a single workflow run be traced end-to-end across every service's logs.
        String correlationId = request.getHeader(CorrelationIdUtil.HEADER_NAME);
        CorrelationIdUtil.setCorrelationId(correlationId);
        response.setHeader(CorrelationIdUtil.HEADER_NAME, CorrelationIdUtil.getCorrelationId());

        try {
            filterChain.doFilter(request, response);
        } finally {
            // TEMPORARY DEBUG: confirms this filter's invocation of the rest
            // of the chain actually returned (i.e. nothing downstream threw
            // past this point) and what the final response status was.
            TEMP_DEBUG_LOG.info("<<< EXIT JwtAuthenticationFilter uri={} responseStatus={}",
                    request.getRequestURI(), response.getStatus());
            CorrelationIdUtil.clear();
        }
    }

    private String resolveToken(HttpServletRequest request) {
        String bearer = request.getHeader(HEADER);
        if (bearer != null && bearer.startsWith(PREFIX)) {
            return bearer.substring(PREFIX.length());
        }
        return null;
    }
}
