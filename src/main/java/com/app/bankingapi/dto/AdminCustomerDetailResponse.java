package com.app.bankingapi.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record AdminCustomerDetailResponse(Long id, String fullName, String email, String maskedPhoneNumber,
        String role, boolean suspended, OffsetDateTime createdAt, List<AccountResponse> accounts) {}
