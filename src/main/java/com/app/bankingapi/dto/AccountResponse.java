package com.app.bankingapi.dto;

import java.math.BigDecimal;

public record AccountResponse(Long id, String accountNumber, String accountType, BigDecimal balance,
        String status, String ownerEmail) {
}
