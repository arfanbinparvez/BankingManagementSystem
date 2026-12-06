package com.app.bankingapi.controller;

import org.springframework.http.ResponseEntity;
import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.app.bankingapi.dto.AdminMfaResetRequest;
import com.app.bankingapi.dto.MfaAdminAuditResponse;
import com.app.bankingapi.service.AccountService;
import com.app.bankingapi.service.MfaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/users")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Admin MFA", description = "Audited administrator MFA recovery operations")
public class AdminMfaController {
    private final MfaService mfaService;
    private final AccountService accountService;

    public AdminMfaController(MfaService mfaService, AccountService accountService) {
        this.mfaService = mfaService;
        this.accountService = accountService;
    }

    @PostMapping("/{userId}/mfa/reset")
    @Operation(summary = "Reset a user's MFA and require setup at next login")
    public ResponseEntity<Void> resetMfa(@PathVariable Long userId,
            @Valid @RequestBody AdminMfaResetRequest request) {
        mfaService.adminResetMfa(userId, accountService.getCurrentUserId(), request.reason());
        return ResponseEntity.noContent().build();
    }

    @org.springframework.web.bind.annotation.GetMapping("/{userId}/mfa/audit")
    @Operation(summary = "Read immutable MFA reset audit history")
    public ResponseEntity<List<MfaAdminAuditResponse>> getMfaAudit(@PathVariable Long userId) {
        return ResponseEntity.ok(mfaService.getMfaAdminAudit(userId));
    }
}
