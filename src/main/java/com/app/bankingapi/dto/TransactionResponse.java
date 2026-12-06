package com.app.bankingapi.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record TransactionResponse(Long id, UUID referenceId, String type, BigDecimal amount,
        String sourceAccountNumber, String destinationAccountNumber, String status, OffsetDateTime transactionTime) {
}
