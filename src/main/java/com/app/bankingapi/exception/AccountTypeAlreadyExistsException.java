package com.app.bankingapi.exception;

public class AccountTypeAlreadyExistsException extends RuntimeException {

    public AccountTypeAlreadyExistsException(String typeName) {
        super("Account type already exists: " + typeName);
    }
}
