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

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/account-types")
@SecurityRequirement(name = "bearerAuth")
public class AdminAccountTypeController {

    private final AccountTypeService accountTypeService;

    public AdminAccountTypeController(AccountTypeService accountTypeService) {
        this.accountTypeService = accountTypeService;
    }

    @GetMapping
    public ResponseEntity<List<AccountTypeResponse>> listAll() {
        return ResponseEntity.ok(accountTypeService.listAll());
    }

    @PostMapping
    public ResponseEntity<AccountTypeResponse> create(@Valid @RequestBody AccountTypeCreateRequest request) {
        AccountTypeResponse created = accountTypeService.create(request);
        return ResponseEntity.created(URI.create("/api/admin/account-types/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<AccountTypeResponse> update(@PathVariable Long id,
            @Valid @RequestBody AccountTypeUpdateRequest request) {
        return ResponseEntity.ok(accountTypeService.update(id, request));
    }
}
