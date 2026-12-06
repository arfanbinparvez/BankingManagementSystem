package com.app.bankingapi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record MfaPhoneVerificationRequest(
        @NotBlank @Pattern(regexp = "^[0-9]{6}$") String code) {}
