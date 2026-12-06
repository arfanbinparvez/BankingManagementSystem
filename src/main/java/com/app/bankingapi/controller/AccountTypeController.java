package com.app.bankingapi.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.app.bankingapi.dto.AccountTypeResponse;
import com.app.bankingapi.service.AccountTypeService;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/account-types")
@SecurityRequirement(name = "bearerAuth")
public class AccountTypeController {

    private final AccountTypeService accountTypeService;

    public AccountTypeController(AccountTypeService accountTypeService) {
        this.accountTypeService = accountTypeService;
    }

    @GetMapping
    public ResponseEntity<List<AccountTypeResponse>> listActive() {
        return ResponseEntity.ok(accountTypeService.listActive());
    }
}
