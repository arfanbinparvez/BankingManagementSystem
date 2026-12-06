package com.app.bankingapi.dto;

import jakarta.validation.constraints.NotBlank;

public record MfaEnrollmentRequest(@NotBlank String challengeId) {
}
