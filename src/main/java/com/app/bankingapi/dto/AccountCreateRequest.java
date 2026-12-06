package com.app.bankingapi.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

public record AccountCreateRequest(
        @NotBlank(message = "Account type is required") String accountTypeName,
        @Digits(integer = 17, fraction = 2, message = "Initial deposit must have at most 2 decimal places")
        @PositiveOrZero(message = "Initial deposit must not be negative") BigDecimal initialDeposit) {
}
