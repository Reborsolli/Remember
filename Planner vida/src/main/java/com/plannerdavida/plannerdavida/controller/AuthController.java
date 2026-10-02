package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody LoginRequest request) {
        var attempt = auth.login(request.email(), request.password());

        if (!"SUCCESS".equals(attempt.status())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("authenticated", false, "message", attempt.status()));
        }

        return ResponseEntity.ok(successBody(attempt.result()));
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody RegisterRequest request) {
        var attempt = auth.register(request.name(), request.email(), request.password());

        if (!"SUCCESS".equals(attempt.status())) {
            HttpStatus status = "EMAIL_ALREADY_EXISTS".equals(attempt.status())
                    ? HttpStatus.CONFLICT
                    : HttpStatus.BAD_REQUEST;

            return ResponseEntity.status(status)
                    .body(Map.of("authenticated", false, "message", attempt.status()));
        }

        return ResponseEntity.status(HttpStatus.CREATED).body(successBody(attempt.result()));
    }

    @GetMapping("/google/config")
    public Map<String, Object> googleConfig() {
        return Map.of("clientId", auth.googleClientId());
    }

    @PostMapping("/google")
    public ResponseEntity<Map<String, Object>> google(@RequestBody GoogleRequest request) {
        var attempt = auth.loginWithGoogle(request.credential());

        if (!"SUCCESS".equals(attempt.status())) {
            HttpStatus status = "GOOGLE_NOT_CONFIGURED".equals(attempt.status())
                    ? HttpStatus.SERVICE_UNAVAILABLE
                    : HttpStatus.UNAUTHORIZED;

            return ResponseEntity.status(status)
                    .body(Map.of("authenticated", false, "message", attempt.status()));
        }

        return ResponseEntity.ok(successBody(attempt.result()));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        auth.logout(extractToken(authorization));
    }

    private Map<String, Object> successBody(AuthService.LoginResult result) {
        return Map.of(
                "authenticated", true,
                "token", result.token(),
                "user", Map.of(
                        "id", result.userId(),
                        "name", result.name(),
                        "email", result.email()
                )
        );
    }

    private String extractToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) return null;
        return authorization.substring(7).trim();
    }

    public record LoginRequest(String email, String password) {}
    public record RegisterRequest(String name, String email, String password) {}
    public record GoogleRequest(String credential) {}
}
