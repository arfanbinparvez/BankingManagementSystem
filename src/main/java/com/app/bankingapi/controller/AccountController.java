package com.app.bankingapi.controller;

import java.util.List;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.app.bankingapi.dto.AccountCreateRequest;
import com.app.bankingapi.dto.AccountResponse;
import com.app.bankingapi.service.AccountService;
import com.app.bankingapi.service.AccountLifecycleService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/accounts")
@Validated
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Accounts", description = "Customer account access and owner-controlled lifecycle operations")
public class AccountController {

    private final AccountService accountService;
    private final AccountLifecycleService lifecycleService;

    public AccountController(AccountService accountService, AccountLifecycleService lifecycleService) {
        this.accountService = accountService;
        this.lifecycleService = lifecycleService;
    }

    @GetMapping
    public ResponseEntity<List<AccountResponse>> listAccounts() {
        return ResponseEntity.ok(accountService.listAccounts(accountService.getCurrentUserId()));
    }

    @GetMapping("/{accountNumber}")
    public ResponseEntity<AccountResponse> getAccount(@PathVariable String accountNumber) {
        return ResponseEntity.ok(
                accountService.getAccount(accountService.getCurrentUserId(), accountNumber));
    }

    @PostMapping
    public ResponseEntity<AccountResponse> createAccount(@Valid @RequestBody AccountCreateRequest request) {
        return ResponseEntity.ok(accountService.createAccount(accountService.getCurrentUserId(), request));
    }

    @PostMapping("/{accountNumber}/close")
    @Operation(summary = "Close an owned zero-balance account")
    public ResponseEntity<AccountResponse> closeAccount(@PathVariable String accountNumber) {
        return ResponseEntity.ok(lifecycleService.closeOwnedAccount(accountService.getCurrentUserId(), accountNumber));
    }
}
