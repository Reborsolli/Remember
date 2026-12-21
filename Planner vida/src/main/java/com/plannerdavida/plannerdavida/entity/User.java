package com.plannerdavida.plannerdavida.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "planner_users")
public class User {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable=false, length=120)
    private String name;

    @Column(name="birth_date")
    private LocalDate birthDate;

    @Column(nullable=false, length=2000)
    private String diagnoses = "";

    @Column(nullable=false, unique=true, length=180)
    private String email;

    @Column(name="password_hash", length=500)
    private String passwordHash;

    @Column(name="google_subject", unique=true, length=255)
    private String googleSubject;

    @Column(name="email_verified", nullable=false)
    private boolean emailVerified = true;

    @Column(name="email_verification_token_hash", length=64)
    private String emailVerificationTokenHash;

    @Column(name="email_verification_code_hash", length=64)
    private String emailVerificationCodeHash;

    @Column(name="email_verification_expires_at")
    private LocalDateTime emailVerificationExpiresAt;

    @Column(name="email_verification_attempts", nullable=false)
    private int emailVerificationAttempts;

    @Column(name="email_verification_last_sent_at")
    private LocalDateTime emailVerificationLastSentAt;

    @Column(name="welcome_email_sent", nullable=false)
    private boolean welcomeEmailSent = true;

    @Column(name="password_reset_token_hash", length=64)
    private String passwordResetTokenHash;

    @Column(name="password_reset_code_hash", length=64)
    private String passwordResetCodeHash;

    @Column(name="password_reset_expires_at")
    private LocalDateTime passwordResetExpiresAt;

    @Column(name="password_reset_attempts", nullable=false)
    private int passwordResetAttempts;

    @Column(name="password_reset_last_sent_at")
    private LocalDateTime passwordResetLastSentAt;

    @Column(name="deleted_at")
    private LocalDateTime deletedAt;

    public User() {}

    public User(String name, String email) {
        this.name=name;
        this.email=email;
    }

    public Long getId(){return id;}
    public String getName(){return name;}
    public LocalDate getBirthDate(){return birthDate;}
    public String getDiagnoses(){return diagnoses;}
    public String getEmail(){return email;}
    public String getPasswordHash(){return passwordHash;}
    public boolean isEmailVerified(){return emailVerified;}
    public String getEmailVerificationTokenHash(){return emailVerificationTokenHash;}
    public String getEmailVerificationCodeHash(){return emailVerificationCodeHash;}
    public LocalDateTime getEmailVerificationExpiresAt(){return emailVerificationExpiresAt;}
    public int getEmailVerificationAttempts(){return emailVerificationAttempts;}
    public LocalDateTime getEmailVerificationLastSentAt(){return emailVerificationLastSentAt;}
    public boolean isWelcomeEmailSent(){return welcomeEmailSent;}
    public String getPasswordResetTokenHash(){return passwordResetTokenHash;}
    public String getPasswordResetCodeHash(){return passwordResetCodeHash;}
    public LocalDateTime getPasswordResetExpiresAt(){return passwordResetExpiresAt;}
    public int getPasswordResetAttempts(){return passwordResetAttempts;}
    public LocalDateTime getPasswordResetLastSentAt(){return passwordResetLastSentAt;}
    public LocalDateTime getDeletedAt(){return deletedAt;}

    public void setName(String v){name=v;}
    public void setBirthDate(LocalDate v){birthDate=v;}
    public void setDiagnoses(String v){diagnoses=v;}
    public void setEmail(String v){email=v;}
    public void setPasswordHash(String v){passwordHash=v;}
    public void setGoogleSubject(String v){googleSubject=v;}
    public void setEmailVerified(boolean v){emailVerified=v;}
    public void setEmailVerificationTokenHash(String v){emailVerificationTokenHash=v;}
    public void setEmailVerificationCodeHash(String v){emailVerificationCodeHash=v;}
    public void setEmailVerificationExpiresAt(LocalDateTime v){emailVerificationExpiresAt=v;}
    public void setEmailVerificationAttempts(int v){emailVerificationAttempts=v;}
    public void setEmailVerificationLastSentAt(LocalDateTime v){emailVerificationLastSentAt=v;}
    public void setWelcomeEmailSent(boolean v){welcomeEmailSent=v;}
    public void setPasswordResetTokenHash(String v){passwordResetTokenHash=v;}
    public void setPasswordResetCodeHash(String v){passwordResetCodeHash=v;}
    public void setPasswordResetExpiresAt(LocalDateTime v){passwordResetExpiresAt=v;}
    public void setPasswordResetAttempts(int v){passwordResetAttempts=v;}
    public void setPasswordResetLastSentAt(LocalDateTime v){passwordResetLastSentAt=v;}
    public void setDeletedAt(LocalDateTime v){deletedAt=v;}
}
