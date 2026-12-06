package com.app.bankingapi.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.app.bankingapi.dto.AdminCustomerDetailResponse;
import com.app.bankingapi.dto.AdminCustomerResponse;
import com.app.bankingapi.dto.AdminReasonRequest;
import com.app.bankingapi.service.AccountService;
import com.app.bankingapi.service.AdminCustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/admin/users")
@Validated
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Admin customers", description = "Customer lookup and audited access controls")
public class AdminCustomerController {
    private final AdminCustomerService customerService;
    private final AccountService accountService;

    public AdminCustomerController(AdminCustomerService customerService, AccountService accountService) {
        this.customerService = customerService;
        this.accountService = accountService;
    }

    @GetMapping
    @Operation(summary = "Search customers by name or email")
    public ResponseEntity<Page<AdminCustomerResponse>> search(
            @RequestParam(required = false) @Size(max = 100) String query,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok(customerService.search(query,
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"))));
    }

    @GetMapping("/{userId}")
    @Operation(summary = "View a customer profile and account overview")
    public ResponseEntity<AdminCustomerDetailResponse> get(@PathVariable Long userId) {
        return ResponseEntity.ok(customerService.get(userId));
    }

    @PostMapping("/{userId}/suspend")
    @Operation(summary = "Suspend a customer and revoke existing JWTs")
    public ResponseEntity<AdminCustomerResponse> suspend(@PathVariable Long userId,
            @Valid @RequestBody AdminReasonRequest request) {
        return ResponseEntity.ok(customerService.suspend(userId, accountService.getCurrentUserId(), request.reason()));
    }

    @PostMapping("/{userId}/reactivate")
    @Operation(summary = "Reactivate a suspended customer")
    public ResponseEntity<AdminCustomerResponse> reactivate(@PathVariable Long userId,
            @Valid @RequestBody AdminReasonRequest request) {
        return ResponseEntity.ok(customerService.reactivate(userId, accountService.getCurrentUserId(), request.reason()));
    }
}
