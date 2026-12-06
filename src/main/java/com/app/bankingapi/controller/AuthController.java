package com.app.bankingapi.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.app.bankingapi.dto.AuthFlowResponse;
import com.app.bankingapi.dto.LoginRequest;
import com.app.bankingapi.dto.MfaCodeRequest;
import com.app.bankingapi.dto.MfaCompletionResponse;
import com.app.bankingapi.dto.MfaEnrollmentRequest;
import com.app.bankingapi.dto.MfaEnrollmentResponse;
import com.app.bankingapi.dto.MfaRecoveryRequest;
import com.app.bankingapi.dto.MfaReEnrollmentRequest;
import com.app.bankingapi.dto.MfaChallengeRequest;
import com.app.bankingapi.dto.MfaSmsResponse;
import com.app.bankingapi.dto.RegisterRequest;
import com.app.bankingapi.service.AuthService;
import com.app.bankingapi.service.MfaService;
import com.app.bankingapi.service.AccountService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
@Validated
@Tag(name = "Authentication", description = "Password login followed by mandatory authenticator-app MFA")
public class AuthController {

    private final AuthService authService;
    private final MfaService mfaService;
    private final AccountService accountService;

    public AuthController(AuthService authService, MfaService mfaService, AccountService accountService) {
        this.authService = authService;
        this.mfaService = mfaService;
        this.accountService = accountService;
    }

    @PostMapping("/register")
    @Operation(summary = "Register and begin required MFA setup")
    public ResponseEntity<AuthFlowResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(authService.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Verify password and begin MFA login or setup")
    public ResponseEntity<AuthFlowResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/mfa/enrollment")
    @Operation(summary = "Get the QR code and key for MFA enrollment")
    public ResponseEntity<MfaEnrollmentResponse> beginEnrollment(
            @Valid @RequestBody MfaEnrollmentRequest request) {
        return ResponseEntity.ok(mfaService.beginEnrollment(request.challengeId()));
    }

    @PostMapping("/mfa/enrollment/verify")
    @Operation(summary = "Confirm authenticator setup and receive a JWT and one-time recovery codes")
    public ResponseEntity<MfaCompletionResponse> completeEnrollment(@Valid @RequestBody MfaCodeRequest request) {
        return ResponseEntity.ok(mfaService.completeEnrollment(request.challengeId(), request.code()));
    }

    @PostMapping("/mfa/verify")
    @Operation(summary = "Complete login with a six-digit authenticator code")
    public ResponseEntity<MfaCompletionResponse> verifyMfa(@Valid @RequestBody MfaCodeRequest request) {
        return ResponseEntity.ok(mfaService.verifyLoginCode(request.challengeId(), request.code()));
    }

    @PostMapping("/mfa/sms/send")
    @Operation(summary = "Send an SMS fallback code to the phone on the account")
    public ResponseEntity<MfaSmsResponse> sendSmsCode(@Valid @RequestBody MfaChallengeRequest request) {
        return ResponseEntity.ok(new MfaSmsResponse("SMS_CODE_SENT", mfaService.sendSmsCode(request.challengeId())));
    }

    @PostMapping("/mfa/sms/verify")
    @Operation(summary = "Complete login with the SMS fallback code")
    public ResponseEntity<MfaCompletionResponse> verifySmsCode(@Valid @RequestBody MfaCodeRequest request) {
        return ResponseEntity.ok(mfaService.verifySmsCode(request.challengeId(), request.code()));
    }

    @PostMapping("/mfa/recovery/verify")
    @Operation(summary = "Complete login with a one-time recovery code")
    public ResponseEntity<AuthFlowResponse> verifyRecovery(@Valid @RequestBody MfaRecoveryRequest request) {
        return ResponseEntity.ok(mfaService.verifyRecoveryCode(request.challengeId(), request.recoveryCode()));
    }

    @PostMapping("/mfa/re-enrollment")
    @Operation(summary = "Verify current MFA and begin replacing the authenticator")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<AuthFlowResponse> beginReEnrollment(@Valid @RequestBody MfaReEnrollmentRequest request) {
        return ResponseEntity.ok(mfaService.beginReEnrollment(accountService.getCurrentUserId(), request.code()));
    }
}
