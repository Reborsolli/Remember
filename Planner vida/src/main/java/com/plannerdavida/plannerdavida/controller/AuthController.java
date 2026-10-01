package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.service.AuthService;
import com.plannerdavida.plannerdavida.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody LoginRequest request) {
        var attempt = auth.login(request.email(), request.password());

        if (attempt.status() == UserService.AuthenticationResult.USER_NOT_FOUND) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("authenticated", false, "message", "USER_NOT_FOUND"));
        }

        if (attempt.status() != UserService.AuthenticationResult.SUCCESS) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("authenticated", false, "message", "INVALID_PASSWORD"));
        }

        var result = attempt.result();
        return ResponseEntity.ok(Map.of(
            "authenticated", true,
            "token", result.token(),
            "user", Map.of("id", result.userId(), "name", result.name(), "email", result.email())
        ));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        auth.logout(extractToken(authorization));
    }

    private String extractToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) return null;
        return authorization.substring(7).trim();
    }

    public record LoginRequest(String email, String password) {}

}
