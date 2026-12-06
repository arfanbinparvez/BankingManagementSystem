package com.app.bankingapi.dto;

public record AccountTypeResponse(Long id, String typeName, String description, boolean active) {
}
