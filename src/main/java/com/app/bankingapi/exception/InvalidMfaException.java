package com.app.bankingapi.exception;

public class InvalidMfaException extends RuntimeException {

    public InvalidMfaException() {
        super("The MFA challenge or verification code is invalid or expired");
    }
}
