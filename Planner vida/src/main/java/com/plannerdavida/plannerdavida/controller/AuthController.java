package com.plannerdavida.plannerdavida.controller;

import com.plannerdavida.plannerdavida.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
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
        var attempt = auth.login(request.email(), request.password(), rememberMe(request.rememberMe()));

        if ("SUCCESS".equals(attempt.status())) {
            return ResponseEntity.ok(successBody(attempt.result()));
        }

        if ("VERIFICATION_REQUIRED".equals(attempt.status())) {
            return ResponseEntity.ok(verificationBody(attempt));
        }

        if ("EMAIL_SEND_FAILED".equals(attempt.status())) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(errorBody(attempt.status()));
        }

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(errorBody(attempt.status()));
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody RegisterRequest request) {
        var attempt = auth.register(request.name(), request.email(), request.password());

        if ("VERIFICATION_REQUIRED".equals(attempt.status())) {
            return ResponseEntity.status(HttpStatus.CREATED).body(verificationBody(attempt));
        }

        if ("EMAIL_SEND_FAILED".equals(attempt.status())) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(errorBody(attempt.status()));
        }

        HttpStatus status = "EMAIL_ALREADY_EXISTS".equals(attempt.status())
                ? HttpStatus.CONFLICT
                : HttpStatus.BAD_REQUEST;

        return ResponseEntity.status(status).body(errorBody(attempt.status()));
    }

    @GetMapping("/google/config")
    public Map<String, Object> googleConfig() {
        return Map.of("clientId", auth.googleClientId());
    }

    @PostMapping("/google")
    public ResponseEntity<Map<String, Object>> google(@RequestBody GoogleRequest request) {
        var attempt = auth.loginWithGoogle(request.credential(), rememberMe(request.rememberMe()));

        if ("SUCCESS".equals(attempt.status())) {
            return ResponseEntity.ok(successBody(attempt.result()));
        }

        if ("VERIFICATION_REQUIRED".equals(attempt.status())) {
            return ResponseEntity.ok(verificationBody(attempt));
        }

        if ("EMAIL_SEND_FAILED".equals(attempt.status())) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(errorBody(attempt.status()));
        }

        HttpStatus status = "GOOGLE_NOT_CONFIGURED".equals(attempt.status())
                ? HttpStatus.SERVICE_UNAVAILABLE
                : HttpStatus.UNAUTHORIZED;

        return ResponseEntity.status(status).body(errorBody(attempt.status()));
    }

    @PostMapping("/email/verify")
    public ResponseEntity<Map<String, Object>> verifyEmail(@RequestBody VerifyEmailRequest request) {
        var attempt = auth.verifyEmail(
                request.token(),
                request.code(),
                rememberMe(request.rememberMe())
        );

        if ("SUCCESS".equals(attempt.status())) {
            return ResponseEntity.ok(successBody(attempt.result()));
        }

        return ResponseEntity.badRequest().body(errorBody(attempt.status()));
    }

    @PostMapping("/email/resend")
    public ResponseEntity<Map<String, Object>> resendVerification(@RequestBody ResendVerificationRequest request) {
        var attempt = auth.resendVerification(request.token());

        if ("VERIFICATION_REQUIRED".equals(attempt.status())) {
            return ResponseEntity.ok(verificationBody(attempt));
        }

        if ("RESEND_TOO_SOON".equals(attempt.status())) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(verificationBody(attempt));
        }

        if ("EMAIL_SEND_FAILED".equals(attempt.status())) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(errorBody(attempt.status()));
        }

        return ResponseEntity.badRequest().body(errorBody(attempt.status()));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        auth.logout(extractToken(authorization));
    }

    @PostMapping("/password/reset/request")
    public ResponseEntity<Map<String, Object>> requestPasswordReset(@RequestBody PasswordResetRequestRequest request) {
        var issue = auth.requestPasswordReset(request.email());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("resetRequested", true);
        body.put("message", issue.status());
        if (issue.token() != null) body.put("resetToken", issue.token());
        if (issue.email() != null) body.put("email", issue.email());
        body.put("retryAfterSeconds", issue.retryAfterSeconds());
        return ResponseEntity.ok(body);
    }

    @PostMapping("/password/reset/resend")
    public ResponseEntity<Map<String, Object>> resendPasswordReset(@RequestBody PasswordResetResendRequest request) {
        var issue = auth.resendPasswordReset(request.token());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("resetRequested", issue.token() != null);
        body.put("message", issue.status());
        if (issue.token() != null) body.put("resetToken", issue.token());
        if (issue.email() != null) body.put("email", issue.email());
        body.put("retryAfterSeconds", issue.retryAfterSeconds());
        HttpStatus status = "RESET_RESEND_TOO_SOON".equals(issue.status())
                ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.OK;
        return ResponseEntity.status(status).body(body);
    }

    @PostMapping("/password/reset/confirm")
    public ResponseEntity<Map<String, Object>> confirmPasswordReset(@RequestBody PasswordResetConfirmRequest request) {
        var result = auth.resetPassword(request.token(), request.code(), request.password());
        if ("SUCCESS".equals(result.status())) {
            return ResponseEntity.ok(Map.of("success", true, "message", "PASSWORD_RESET"));
        }
        return ResponseEntity.badRequest().body(Map.of("success", false, "message", result.status()));
    }

    @DeleteMapping("/account")
    public ResponseEntity<Map<String, Object>> deleteAccount(
            @RequestHeader(value = "Authorization", required = false) String authorization
    ) {
        boolean deleted = auth.deleteAccount(extractToken(authorization));
        if (!deleted) return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("deleted", false, "message", "Sessão inválida."));
        return ResponseEntity.ok(Map.of("deleted", true));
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

    private Map<String, Object> verificationBody(AuthService.LoginAttempt attempt) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("authenticated", false);
        body.put("verificationRequired", true);
        body.put("message", attempt.status());

        if (attempt.verification() != null) {
            if (attempt.verification().token() != null) {
                body.put("verificationToken", attempt.verification().token());
            }
            if (attempt.verification().email() != null) {
                body.put("email", attempt.verification().email());
            }
            body.put("retryAfterSeconds", attempt.verification().retryAfterSeconds());
        }

        return body;
    }

    private Map<String, Object> errorBody(String status) {
        return Map.of(
                "authenticated", false,
                "message", status
        );
    }

    private String extractToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) return null;
        return authorization.substring(7).trim();
    }

    private boolean rememberMe(Boolean rememberMe) {
        return !Boolean.FALSE.equals(rememberMe);
    }

    public record LoginRequest(String email, String password, Boolean rememberMe) {}
    public record RegisterRequest(String name, String email, String password) {}
    public record GoogleRequest(String credential, Boolean rememberMe) {}
    public record VerifyEmailRequest(String token, String code, Boolean rememberMe) {}
    public record ResendVerificationRequest(String token) {}
    public record PasswordResetRequestRequest(String email) {}
    public record PasswordResetResendRequest(String token) {}
    public record PasswordResetConfirmRequest(String token, String code, String password) {}
}
