package com.app.bankingapi.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.app.bankingapi.dto.DepositRequest;
import com.app.bankingapi.dto.TransactionResponse;
import com.app.bankingapi.dto.TransferRequest;
import com.app.bankingapi.dto.WithdrawRequest;
import com.app.bankingapi.service.AccountService;
import com.app.bankingapi.service.TransactionService;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.RequestParam;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/transactions")
@Validated
@SecurityRequirement(name = "bearerAuth")
public class TransactionController {

    private final TransactionService transactionService;
    private final AccountService accountService;

    public TransactionController(TransactionService transactionService, AccountService accountService) {
        this.transactionService = transactionService;
        this.accountService = accountService;
    }

    @PostMapping("/deposit")
    public ResponseEntity<TransactionResponse> deposit(@Valid @RequestBody DepositRequest request) {
        Long userId = accountService.getCurrentUserId();
        return ResponseEntity.ok(transactionService.deposit(request.accountNumber(), userId, request));
    }

    @PostMapping("/withdraw")
    public ResponseEntity<TransactionResponse> withdraw(@Valid @RequestBody WithdrawRequest request) {
        Long userId = accountService.getCurrentUserId();
        return ResponseEntity.ok(transactionService.withdraw(request.accountNumber(), userId, request));
    }

    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(@Valid @RequestBody TransferRequest request) {
        return ResponseEntity.ok(transactionService.transfer(accountService.getCurrentUserId(), request));
    }

    @GetMapping
    public ResponseEntity<Page<TransactionResponse>> getTransactions(Pageable pageable) {
        return ResponseEntity.ok(transactionService.getTransactions(accountService.getCurrentUserId(), pageable));
    }
}
