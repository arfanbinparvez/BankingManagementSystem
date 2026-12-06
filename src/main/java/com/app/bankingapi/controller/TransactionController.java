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
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.RequestParam;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Operation;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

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
    @Operation(summary = "List owned transactions", description = "Returns newest transactions first. Pagination uses page (zero-based) and size (1-100). Sorting is fixed by transaction time.")
    public ResponseEntity<Page<TransactionResponse>> getTransactions(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "transactionTime"));
        return ResponseEntity.ok(transactionService.getTransactions(accountService.getCurrentUserId(), pageable));
    }

    @GetMapping("/{referenceId}")
    @Operation(summary = "Get a transaction by reference ID", description = "Returns the transaction only when the caller owns its source or destination account.")
    public ResponseEntity<TransactionResponse> getTransaction(@PathVariable UUID referenceId) {
        return ResponseEntity.ok(
                transactionService.getTransaction(accountService.getCurrentUserId(), referenceId));
    }
}
