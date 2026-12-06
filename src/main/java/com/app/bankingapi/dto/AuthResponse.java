package com.app.bankingapi.dto;

public record AuthResponse(String token, String type, Long id, String email) {
}
