
package com.app.bankingapi.entity;

import java.time.OffsetDateTime;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(name = "phone_number", length = 20)
    private String phoneNumber;

    @Column(name = "pending_phone_number", length = 20)
    private String pendingPhoneNumber;

    @Column(name = "phone_verification_code_hash", length = 100)
    private String phoneVerificationCodeHash;

    @Column(name = "phone_verification_expires_at")
    private OffsetDateTime phoneVerificationExpiresAt;

    @Column(name = "phone_verification_sent_at")
    private OffsetDateTime phoneVerificationSentAt;

    @Column(name = "phone_verification_attempts", nullable = false)
    private int phoneVerificationAttempts;

    @Column(nullable = false)
    private String password;

    @Column(nullable = false, length = 30)
    private String role;

    @Column(name = "mfa_enabled", nullable = false)
    private boolean mfaEnabled;

    @Column(name = "encrypted_mfa_secret", length = 512)
    private String encryptedMfaSecret;

    @Column(name = "mfa_last_used_step", nullable = false)
    private long mfaLastUsedStep = -1;

    @Column(name = "token_version", nullable = false)
    private int tokenVersion;

    @Column(name = "suspended", nullable = false)
    private boolean suspended;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}
