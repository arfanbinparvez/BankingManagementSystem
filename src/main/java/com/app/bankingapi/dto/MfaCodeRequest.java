package com.app.bankingapi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record MfaCodeRequest(
        @NotBlank String challengeId,
        @NotBlank @Pattern(regexp = "[0-9]{6}", message = "Code must be six digits") String code) {
}
