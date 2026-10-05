package com.plannerdavida.plannerdavida.service;

import com.plannerdavida.plannerdavida.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Service
public class AuthService {
    private final UserService users;
    private final SessionService sessions;
    private final EmailService emailService;
    private final RestClient restClient = RestClient.create();

    @Value("${app.google.client-id:}")
    private String googleClientId;

    public AuthService(UserService users, SessionService sessions, EmailService emailService) {
        this.users = users;
        this.sessions = sessions;
        this.emailService = emailService;
    }

    public LoginAttempt login(String email, String password) {
        UserService.AuthenticationResult result = users.authenticate(email, password);

        if (result != UserService.AuthenticationResult.SUCCESS) {
            return new LoginAttempt(result.name(), null);
        }

        User user = users.findByEmail(email);
        return success(user);
    }

    public LoginAttempt register(String name, String email, String password) {
        try {
            User user = users.register(name, email, password);
            emailService.sendAccountCreated(user.getName(), user.getEmail());
            return success(user);
        } catch (IllegalArgumentException ex) {
            return new LoginAttempt(ex.getMessage(), null);
        }
    }

    public LoginAttempt loginWithGoogle(String credential) {
        if (googleClientId == null || googleClientId.isBlank()) {
            return new LoginAttempt("GOOGLE_NOT_CONFIGURED", null);
        }

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = restClient.get()
                    .uri("https://oauth2.googleapis.com/tokeninfo?id_token={credential}", credential)
                    .retrieve()
                    .body(Map.class);

            if (payload == null) {
                return new LoginAttempt("INVALID_GOOGLE_TOKEN", null);
            }

            String audience = String.valueOf(payload.getOrDefault("aud", ""));
            String issuer = String.valueOf(payload.getOrDefault("iss", ""));
            String email = String.valueOf(payload.getOrDefault("email", ""));
            String subject = String.valueOf(payload.getOrDefault("sub", ""));
            String name = String.valueOf(payload.getOrDefault("name", ""));
            boolean emailVerified = Boolean.parseBoolean(
                    String.valueOf(payload.getOrDefault("email_verified", "false"))
            );

            if (!googleClientId.equals(audience)
                    || !("accounts.google.com".equals(issuer) || "https://accounts.google.com".equals(issuer))
                    || subject.isBlank()
                    || email.isBlank()
                    || !emailVerified) {
                return new LoginAttempt("INVALID_GOOGLE_TOKEN", null);
            }

            UserService.GoogleUserResult googleUser =
                    users.findOrCreateGoogleUser(name, email, subject);

            // O e-mail de boas-vindas é enviado SOMENTE quando o Google
            // cria a conta pela primeira vez. Nos próximos logins, não envia novamente.
            if (googleUser.created()) {
                emailService.sendWelcomeEmail(
                        googleUser.user().getName(),
                        googleUser.user().getEmail()
                );
            }

            // O login segue normalmente após o cadastro/e-mail.
            return success(googleUser.user());
        } catch (Exception ex) {
            return new LoginAttempt("INVALID_GOOGLE_TOKEN", null);
        }
    }

    public String googleClientId() {
        return googleClientId == null ? "" : googleClientId;
    }

    private LoginAttempt success(User user) {
        String token = sessions.create(user);
        return new LoginAttempt(
                UserService.AuthenticationResult.SUCCESS.name(),
                new LoginResult(token, user.getId(), user.getName(), user.getEmail())
        );
    }

    public Long validate(String token) {
        return sessions.validate(token);
    }

    public void logout(String token) {
        sessions.logout(token);
    }

    public record LoginResult(String token, Long userId, String name, String email) {}
    public record LoginAttempt(String status, LoginResult result) {}
}