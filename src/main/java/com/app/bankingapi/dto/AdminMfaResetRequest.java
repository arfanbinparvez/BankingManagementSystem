package com.app.bankingapi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminMfaResetRequest(@NotBlank @Size(max = 500) String reason) {}
