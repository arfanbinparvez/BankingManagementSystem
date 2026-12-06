package com.app.bankingapi.entity;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "mfa_challenges")
@Getter
@Setter
@NoArgsConstructor
public class MfaChallenge {

    @Id
    @Column(name = "challenge_hash", nullable = false, length = 64)
    private String challengeHash;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MfaChallengePurpose purpose;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Column(name = "pending_secret", length = 512)
    private String pendingSecret;

    @Column(name = "sms_code_hash", length = 100)
    private String smsCodeHash;

    @Column(name = "sms_expires_at")
    private OffsetDateTime smsExpiresAt;

    @Column(name = "sms_sent_at")
    private OffsetDateTime smsSentAt;

    @Column(name = "sms_send_count", nullable = false)
    private int smsSendCount;
}
