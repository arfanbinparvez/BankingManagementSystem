package com.app.bankingapi.exception;

public class SmsNotConfiguredException extends RuntimeException {
    public SmsNotConfiguredException() {
        super("SMS verification is unavailable");
    }
}
