package com.app.bankingapi.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.app.bankingapi.dto.AccountTypeCreateRequest;
import com.app.bankingapi.dto.AccountTypeResponse;
import com.app.bankingapi.dto.AccountTypeUpdateRequest;
import com.app.bankingapi.service.AccountTypeService;
import com.app.bankingapi.service.AccountService;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/account-types")
@Validated
@SecurityRequirement(name = "bearerAuth")
public class AdminAccountTypeController {

    private final AccountTypeService accountTypeService;
    private final AccountService accountService;

    public AdminAccountTypeController(AccountTypeService accountTypeService, AccountService accountService) {
        this.accountTypeService = accountTypeService;
        this.accountService = accountService;
    }

    @GetMapping
    public ResponseEntity<List<AccountTypeResponse>> listAll() {
        return ResponseEntity.ok(accountTypeService.listAll());
    }

    @PostMapping
    public ResponseEntity<AccountTypeResponse> create(@Valid @RequestBody AccountTypeCreateRequest request,
            @RequestParam(required = false) @Size(max = 500) String reason) {
        AccountTypeResponse created = accountTypeService.create(request, accountService.getCurrentUserId(), reason);
        return ResponseEntity.created(URI.create("/api/admin/account-types/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<AccountTypeResponse> update(@PathVariable Long id,
            @Valid @RequestBody AccountTypeUpdateRequest request,
            @RequestParam(required = false) @Size(max = 500) String reason) {
        return ResponseEntity.ok(accountTypeService.update(id, request, accountService.getCurrentUserId(), reason));
    }
}
