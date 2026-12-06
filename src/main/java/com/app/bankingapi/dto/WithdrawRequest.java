package com.app.bankingapi.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record WithdrawRequest(
        @NotBlank(message = "Account number is required") String accountNumber,
        @NotNull(message = "Amount is required")
        @Digits(integer = 17, fraction = 2, message = "Amount must have at most 2 decimal places")
        @Positive(message = "Amount must be positive") BigDecimal amount) {
}
