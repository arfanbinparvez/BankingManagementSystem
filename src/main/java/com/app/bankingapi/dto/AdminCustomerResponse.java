package com.app.bankingapi.dto;

import java.time.OffsetDateTime;

public record AdminCustomerResponse(Long id, String fullName, String email, String maskedPhoneNumber,
        String role, boolean suspended, OffsetDateTime createdAt) {}
