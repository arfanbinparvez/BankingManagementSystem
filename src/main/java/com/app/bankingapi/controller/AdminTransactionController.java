package com.app.bankingapi.controller;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.app.bankingapi.dto.TransactionResponse;
import com.app.bankingapi.service.AdminTransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/admin/transactions")
@Validated
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Admin transaction investigation", description = "Paginated, read-only transaction searches")
public class AdminTransactionController {
    private final AdminTransactionService transactionService;

    public AdminTransactionController(AdminTransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @GetMapping
    @Operation(summary = "Search transactions by reference, account, customer, or time range")
    public ResponseEntity<Page<TransactionResponse>> search(
            @RequestParam(required = false) UUID referenceId,
            @RequestParam(required = false) @Size(max = 10) String accountNumber,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) OffsetDateTime from,
            @RequestParam(required = false) OffsetDateTime to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok(transactionService.search(referenceId, accountNumber, customerId, from, to,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "transactionTime"))));
    }
}
