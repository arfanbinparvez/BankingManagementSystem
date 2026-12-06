package com.app.bankingapi.dto;

import jakarta.validation.constraints.NotBlank;

public record MfaChallengeRequest(@NotBlank String challengeId) {}
