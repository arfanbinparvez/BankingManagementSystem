package com.app.bankingapi.dto;

import java.util.List;

public record MfaCompletionResponse(String token, String type, Long id, String email,
        List<String> recoveryCodes) {
}
