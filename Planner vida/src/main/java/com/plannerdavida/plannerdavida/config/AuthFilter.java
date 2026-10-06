package com.plannerdavida.plannerdavida.config;

import com.plannerdavida.plannerdavida.service.AuthService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class AuthFilter extends OncePerRequestFilter {
    private final AuthService auth;

    public AuthFilter(AuthService auth) { this.auth = auth; }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "OPTIONS".equalsIgnoreCase(request.getMethod())
            || path.equals("/api/auth/login")
            || path.equals("/api/auth/register")
            || path.equals("/api/auth/google")
            || path.equals("/api/auth/google/config")
            || path.equals("/api/auth/email/verify")
            || path.equals("/api/auth/email/resend")
            || path.equals("/api/auth/logout");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        String token = authorization != null && authorization.startsWith("Bearer ")
                ? authorization.substring(7).trim() : null;

        if (auth.validate(token) == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"authenticated\":false,\"message\":\"Sessão inválida ou expirada.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
