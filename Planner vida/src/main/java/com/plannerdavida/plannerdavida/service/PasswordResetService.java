package com.plannerdavida.plannerdavida.service;

import com.plannerdavida.plannerdavida.entity.User;
import com.plannerdavida.plannerdavida.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class PasswordResetService {
    private static final int MAX_ATTEMPTS = 5;
    private static final int EXPIRATION_MINUTES = 10;
    private static final int RESEND_COOLDOWN_SECONDS = 60;

    private final UserRepository repository;
    private final EmailService emailService;
    private final UserService users;
    private final SecureRandom random = new SecureRandom();

    public PasswordResetService(UserRepository repository, EmailService emailService, UserService users) {
        this.repository = repository;
        this.emailService = emailService;
        this.users = users;
    }

    public Issue request(String email) {
        if (email == null || email.isBlank()) return new Issue(false, null, 0, "USER_NOT_FOUND", null);
        User user = repository.findFirstByEmailIgnoreCase(email.trim()).orElse(null);
        if (user == null || user.getDeletedAt() != null) {
            return new Issue(true, null, 0, "RESET_REQUESTED", null);
        }
        return issue(user);
    }

    public Issue resend(String token) {
        User user = findByToken(token);
        if (user == null) return new Issue(false, null, 0, "INVALID_RESET_TOKEN", null);

        LocalDateTime lastSent = user.getPasswordResetLastSentAt();
        if (lastSent != null) {
            long elapsed = Duration.between(lastSent, LocalDateTime.now()).getSeconds();
            if (elapsed < RESEND_COOLDOWN_SECONDS) {
                return new Issue(false, token, RESEND_COOLDOWN_SECONDS - elapsed,
                        "RESET_RESEND_TOO_SOON", user.getEmail());
            }
        }
        return issue(user);
    }

    public Result reset(String token, String code, String password) {
        if (token == null || token.isBlank() || code == null || !code.matches("\\d{6}")) {
            return Result.invalid("INVALID_RESET_CODE");
        }
        if (password == null || password.length() < 6) return Result.invalid("WEAK_PASSWORD");

        User user = findByToken(token);
        if (user == null) return Result.invalid("INVALID_RESET_TOKEN");
        if (user.getPasswordResetExpiresAt() == null ||
            user.getPasswordResetExpiresAt().isBefore(LocalDateTime.now())) {
            return Result.invalid("RESET_CODE_EXPIRED");
        }
        if (user.getPasswordResetAttempts() >= MAX_ATTEMPTS) {
            return Result.invalid("RESET_ATTEMPTS_EXCEEDED");
        }
        if (!constantTimeEquals(user.getPasswordResetCodeHash(), hash(code))) {
            user.setPasswordResetAttempts(user.getPasswordResetAttempts() + 1);
            repository.save(user);
            return Result.invalid("INVALID_RESET_CODE");
        }

        user.setPasswordHash(users.hashPassword(password));
        user.setPasswordResetTokenHash(null);
        user.setPasswordResetCodeHash(null);
        user.setPasswordResetExpiresAt(null);
        user.setPasswordResetAttempts(0);
        user.setPasswordResetLastSentAt(null);
        repository.save(user);
        return Result.valid();
    }

    public void softDelete(User user) {
        user.setDeletedAt(LocalDateTime.now());
        user.setPasswordHash(null);
        user.setGoogleSubject(null);
        repository.save(user);
    }

    private Issue issue(User user) {
        LocalDateTime now = LocalDateTime.now();
        String token = UUID.randomUUID().toString() + UUID.randomUUID();
        String code = String.format("%06d", random.nextInt(1_000_000));

        user.setPasswordResetTokenHash(hash(token));
        user.setPasswordResetCodeHash(hash(code));
        user.setPasswordResetExpiresAt(now.plusMinutes(EXPIRATION_MINUTES));
        user.setPasswordResetAttempts(0);
        repository.save(user);

        boolean sent = emailService.sendPasswordResetCode(user.getName(), user.getEmail(), code);
        if (!sent) return new Issue(false, null, 0, "EMAIL_SEND_FAILED", user.getEmail());

        user.setPasswordResetLastSentAt(now);
        repository.save(user);
        return new Issue(true, token, 0, "RESET_REQUESTED", user.getEmail());
    }

    private User findByToken(String token) {
        if (token == null || token.isBlank()) return null;
        return repository.findFirstByPasswordResetTokenHash(hash(token)).orElse(null);
    }

    private String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Não foi possível proteger a recuperação.", ex);
        }
    }

    private boolean constantTimeEquals(String left, String right) {
        if (left == null || right == null) return false;
        return MessageDigest.isEqual(left.getBytes(StandardCharsets.UTF_8),
                right.getBytes(StandardCharsets.UTF_8));
    }

    public record Issue(boolean sent, String token, long retryAfterSeconds, String status, String email) {}
    public record Result(String status) {
        static Result valid() { return new Result("SUCCESS"); }
        static Result invalid(String status) { return new Result(status); }
    }
}
