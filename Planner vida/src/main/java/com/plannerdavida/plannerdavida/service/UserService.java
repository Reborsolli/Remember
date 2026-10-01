package com.plannerdavida.plannerdavida.service;

import com.plannerdavida.plannerdavida.entity.User;
import com.plannerdavida.plannerdavida.repository.UserRepository;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.SecureRandom;
import java.util.Base64;

@Service
public class UserService {
    private static final int ITERATIONS = 120_000;
    private static final int KEY_LENGTH = 256;
    private final UserRepository repository;

    public UserService(UserRepository repository){this.repository=repository;}

    public User defaultUser() {
        User user = repository.findFirstByOrderByIdAsc().orElseGet(
                () -> repository.save(new User("Ana", "ana@planner.local"))
        );

        if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
            user.setPasswordHash(hashPassword("123456"));
            user = repository.save(user);
        }

        return user;
    }

    public AuthenticationResult authenticate(String email, String password) {
        if (email == null || email.isBlank()) return AuthenticationResult.USER_NOT_FOUND;
        if (password == null) return AuthenticationResult.INVALID_PASSWORD;

        User user = repository.findFirstByEmailIgnoreCase(email.trim()).orElse(null);
        if (user == null) return AuthenticationResult.USER_NOT_FOUND;

        if (user.getPasswordHash() == null || user.getPasswordHash().isBlank()) return AuthenticationResult.INVALID_PASSWORD;
        return verifyPassword(password, user.getPasswordHash()) ? AuthenticationResult.SUCCESS : AuthenticationResult.INVALID_PASSWORD;
    }

    public enum AuthenticationResult { SUCCESS, USER_NOT_FOUND, INVALID_PASSWORD }

    public User findByEmail(String email) { return repository.findFirstByEmailIgnoreCase(email.trim()).orElse(null); }

    private String hashPassword(String password) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);

            PBEKeySpec spec = new PBEKeySpec(
                    password.toCharArray(),
                    salt,
                    ITERATIONS,
                    KEY_LENGTH
            );
            byte[] hash = SecretKeyFactory
                    .getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();

            return ITERATIONS + "$"
                    + Base64.getEncoder().encodeToString(salt) + "$"
                    + Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível proteger a senha.", e);
        }
    }

    private boolean verifyPassword(String password, String stored) {
        try {
            String[] parts = stored.split("\\$");
            if (parts.length != 3) return false;

            int iterations = Integer.parseInt(parts[0]);
            byte[] salt = Base64.getDecoder().decode(parts[1]);
            byte[] expected = Base64.getDecoder().decode(parts[2]);

            PBEKeySpec spec = new PBEKeySpec(
                    password.toCharArray(),
                    salt,
                    iterations,
                    expected.length * 8
            );
            byte[] actual = SecretKeyFactory
                    .getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();

            if (actual.length != expected.length) return false;

            int diff = 0;
            for (int i = 0; i < actual.length; i++) {
                diff |= actual[i] ^ expected[i];
            }
            return diff == 0;
        } catch (Exception e) {
            return false;
        }
    }
}
