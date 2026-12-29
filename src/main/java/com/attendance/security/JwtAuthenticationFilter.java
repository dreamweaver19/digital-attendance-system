package com.attendance.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final com.attendance.repository.UserRepository accounts;
    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, ObjectMapper objectMapper, com.attendance.repository.UserRepository accounts) {
        this.accounts = accounts;
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);

        try {
            var claims = jwtUtil.extractClaims(token);
            String email = claims.getSubject();
            var account = accounts.findByEmail(email).orElseThrow();
            if (!account.getRole().name().equals(claims.get("role", String.class))
                    || !Long.valueOf(account.getSessionVersion()).equals(claims.get("version", Long.class))) {
                sendErrorResponse(response, HttpStatus.UNAUTHORIZED, "Session expired. Sign in again.");
                return;
            }
            if (!account.isEnabled()) {
                sendErrorResponse(response, HttpStatus.UNAUTHORIZED, "Account disabled");
                return;
            }

            if (email != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                                email, null,
                                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + account.getRole())));
                SecurityContextHolder.getContext().setAuthentication(authentication);
                log.debug("Authenticated user {}", email);
            }

        } catch (ExpiredJwtException e) {
            log.debug("Expired JWT token for request: {}", request.getRequestURI());
            sendErrorResponse(response, HttpStatus.UNAUTHORIZED, "Token has expired — please log in again");
            return;
        } catch (MalformedJwtException e) {
            log.warn("Malformed JWT token for request: {}", request.getRequestURI());
            sendErrorResponse(response, HttpStatus.UNAUTHORIZED, "Invalid token format");
            return;
        } catch (RuntimeException e) {
            log.warn("JWT validation failed for request {}: {}", request.getRequestURI(), e.getMessage());
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }

    private void sendErrorResponse(HttpServletResponse response, HttpStatus status, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(),
                Map.of("status", status.value(), "error", status.getReasonPhrase(), "message", message));
    }
}
