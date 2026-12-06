package com.app.bankingapi.dto;

public record MfaSmsResponse(String status, String maskedPhoneNumber) {}
