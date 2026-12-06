package com.app.bankingapi.dto;

public record MfaEnrollmentResponse(String challengeId, String provisioningUri, String qrCodeDataUri,
        String manualEntryKey) {
}
