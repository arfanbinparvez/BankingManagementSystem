package com.app.bankingapi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record MfaPhoneUpdateRequest(
        @NotBlank @Pattern(regexp = "^\\+[1-9][0-9]{7,14}$") String phoneNumber,
        @NotBlank @Pattern(regexp = "^[0-9]{6}$") String authenticatorCode) {}
