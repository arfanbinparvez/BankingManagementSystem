package com.app.bankingapi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MfaRecoveryRequest(
        @NotBlank String challengeId,
        @NotBlank @Size(max = 32) String recoveryCode) {
}
