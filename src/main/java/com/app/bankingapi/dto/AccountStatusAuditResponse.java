package com.app.bankingapi.dto;

import java.time.OffsetDateTime;

public record AccountStatusAuditResponse(String accountNumber, String action, String previousStatus,
        String newStatus, Long actorUserId, OffsetDateTime occurredAt) {
}
