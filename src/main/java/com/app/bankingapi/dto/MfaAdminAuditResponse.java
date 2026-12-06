package com.app.bankingapi.dto;

import java.time.OffsetDateTime;

public record MfaAdminAuditResponse(Long id, Long actorUserId, Long targetUserId,
        String reason, OffsetDateTime occurredAt) {}
