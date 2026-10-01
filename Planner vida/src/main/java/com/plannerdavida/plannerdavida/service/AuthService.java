package com.plannerdavida.plannerdavida.service;

import com.plannerdavida.plannerdavida.entity.User;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {
    private static final Duration TOKEN_TTL = Duration.ofHours(24);
    private record Session(Long userId, Instant expiresAt) {}
    private final UserService users;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public AuthService(UserService users) { this.users = users; }

    public LoginAttempt login(String email, String password) {
        UserService.AuthenticationResult result = users.authenticate(email, password);
        if (result != UserService.AuthenticationResult.SUCCESS) {
            return new LoginAttempt(result, null);
        }

        User user = users.findByEmail(email);
        String token = UUID.randomUUID().toString();
        sessions.put(token, new Session(user.getId(), Instant.now().plus(TOKEN_TTL)));
        return new LoginAttempt(
            UserService.AuthenticationResult.SUCCESS,
            new LoginResult(token, user.getId(), user.getName(), user.getEmail())
        );
    }

    public Long validate(String token) {
        if (token == null || token.isBlank()) return null;
        Session session = sessions.get(token);
        if (session == null) return null;
        if (session.expiresAt().isBefore(Instant.now())) {
            sessions.remove(token);
            return null;
        }
        return session.userId();
    }

    public void logout(String token) {
        if (token != null) sessions.remove(token);
    }

    public record LoginResult(String token, Long userId, String name, String email) {}
    public record LoginAttempt(UserService.AuthenticationResult status, LoginResult result) {}
}
