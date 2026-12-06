package com.app.bankingapi.dto;

import java.time.OffsetDateTime;

public record AdminActionAuditResponse(Long id, Long actorUserId, String targetType, String targetId,
        String action, String reason, String details, OffsetDateTime occurredAt) {}
