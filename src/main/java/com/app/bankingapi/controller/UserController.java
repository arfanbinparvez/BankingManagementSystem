package com.app.bankingapi.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import jakarta.validation.Valid;

import com.app.bankingapi.dto.UserProfileResponse;
import com.app.bankingapi.service.UserService;
import com.app.bankingapi.service.AccountService;
import com.app.bankingapi.service.MfaService;
import com.app.bankingapi.dto.MfaPhoneUpdateRequest;
import com.app.bankingapi.dto.MfaPhoneVerificationRequest;
import com.app.bankingapi.dto.MfaSmsResponse;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/users")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Users", description = "Current authenticated user profile")
public class UserController {

    private final UserService userService;
    private final AccountService accountService;
    private final MfaService mfaService;

    public UserController(UserService userService, AccountService accountService, MfaService mfaService) {
        this.userService = userService;
        this.accountService = accountService;
        this.mfaService = mfaService;
    }

    @GetMapping("/me")
    @Operation(summary = "Get the current user's profile")
    public ResponseEntity<UserProfileResponse> getCurrentProfile() {
        return ResponseEntity.ok(userService.getCurrentProfile());
    }

    @PutMapping("/me/phone")
    @Operation(summary = "Set or replace the SMS fallback phone number")
    public ResponseEntity<MfaSmsResponse> updatePhoneNumber(@Valid @RequestBody MfaPhoneUpdateRequest request) {
        String maskedPhone = mfaService.beginPhoneNumberUpdate(accountService.getCurrentUserId(),
                request.phoneNumber(), request.authenticatorCode());
        return ResponseEntity.ok(new MfaSmsResponse("PHONE_VERIFICATION_SENT", maskedPhone));
    }

    @org.springframework.web.bind.annotation.PostMapping("/me/phone/verify")
    @Operation(summary = "Verify the SMS code sent to the new fallback phone")
    public ResponseEntity<Void> verifyPhoneNumber(@Valid @RequestBody MfaPhoneVerificationRequest request) {
        mfaService.completePhoneNumberUpdate(accountService.getCurrentUserId(), request.code());
        return ResponseEntity.noContent().build();
    }
}
