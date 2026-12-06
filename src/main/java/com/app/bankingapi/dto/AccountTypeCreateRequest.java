package com.app.bankingapi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AccountTypeCreateRequest(
        @NotBlank(message = "Account type name is required")
        @Size(max = 50, message = "Account type name must not exceed 50 characters")
        String typeName,
        @Size(max = 255, message = "Description must not exceed 255 characters")
        String description) {
}
