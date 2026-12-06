package com.app.bankingapi.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.Size;

import com.app.bankingapi.dto.AccountResponse;
import com.app.bankingapi.dto.AccountStatusAuditResponse;
import com.app.bankingapi.service.AccountLifecycleService;
import com.app.bankingapi.service.AccountService;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/admin/accounts")
@Validated
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Admin accounts", description = "Administrator account operations. Requires an ADMIN role.")
public class AdminAccountController {

    private final AccountLifecycleService lifecycleService;
    private final AccountService accountService;

    public AdminAccountController(AccountLifecycleService lifecycleService, AccountService accountService) {
        this.lifecycleService = lifecycleService;
        this.accountService = accountService;
    }

    @GetMapping("/{accountNumber}")
    public ResponseEntity<AccountResponse> getAccount(@PathVariable String accountNumber) {
        return ResponseEntity.ok(lifecycleService.getAccountForAdmin(accountNumber));
    }

    @PostMapping("/{accountNumber}/freeze")
    @Operation(summary = "Freeze an account")
    public ResponseEntity<AccountResponse> freeze(@PathVariable String accountNumber,
            @RequestParam(required = false) @Size(max = 500) String reason) {
        return ResponseEntity.ok(lifecycleService.freezeAccount(accountNumber, accountService.getCurrentUserId(), reason));
    }

    @PostMapping("/{accountNumber}/unfreeze")
    @Operation(summary = "Unfreeze an account")
    public ResponseEntity<AccountResponse> unfreeze(@PathVariable String accountNumber,
            @RequestParam(required = false) @Size(max = 500) String reason) {
        return ResponseEntity.ok(lifecycleService.unfreezeAccount(accountNumber, accountService.getCurrentUserId(), reason));
    }

    @GetMapping("/{accountNumber}/status-history")
    @Operation(summary = "Get immutable account status history")
    public ResponseEntity<List<AccountStatusAuditResponse>> history(@PathVariable String accountNumber) {
        return ResponseEntity.ok(lifecycleService.getStatusHistory(accountNumber));
    }
}
