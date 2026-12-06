package com.app.bankingapi.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TransferRequest(
        @NotBlank(message = "Source account number is required") String sourceAccountNumber,
        @NotBlank(message = "Destination account number is required") String destinationAccountNumber,
        @NotNull(message = "Amount is required")
        @Digits(integer = 17, fraction = 2, message = "Amount must have at most 2 decimal places")
        @Positive(message = "Amount must be positive") BigDecimal amount) {
}
