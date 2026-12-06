package com.app.bankingapi.service;

import static dev.samstevens.totp.util.Utils.getDataUriForImage;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.OptionalLong;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.bankingapi.config.JwtUtil;
import com.app.bankingapi.config.UserDetailsImpl;
import com.app.bankingapi.dto.AuthFlowResponse;
import com.app.bankingapi.dto.MfaCompletionResponse;
import com.app.bankingapi.dto.MfaEnrollmentResponse;
import com.app.bankingapi.entity.MfaChallenge;
import com.app.bankingapi.entity.MfaChallengePurpose;
import com.app.bankingapi.entity.MfaRecoveryCode;
import com.app.bankingapi.entity.User;
import com.app.bankingapi.exception.InvalidMfaException;
import com.app.bankingapi.repository.MfaChallengeRepository;
import com.app.bankingapi.repository.MfaRecoveryCodeRepository;
import com.app.bankingapi.repository.UserRepository;

import dev.samstevens.totp.code.CodeGenerator;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.qr.QrGenerator;
import dev.samstevens.totp.qr.ZxingPngQrGenerator;
import dev.samstevens.totp.recovery.RecoveryCodeGenerator;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.exceptions.CodeGenerationException;

@Service
public class MfaService {

    private static final Duration CHALLENGE_LIFETIME = Duration.ofMinutes(5);
    private static final int MAX_ATTEMPTS = 5;
    private static final int TOTP_PERIOD_SECONDS = 30;
    private static final String ISSUER = "Small Banking API";

    private final MfaChallengeRepository challengeRepository;
    private final MfaRecoveryCodeRepository recoveryCodeRepository;
    private final UserRepository userRepository;
    private final MfaSecretEncryptor secretEncryptor;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final SecureRandom secureRandom = new SecureRandom();
    private final CodeGenerator codeGenerator = new DefaultCodeGenerator(HashingAlgorithm.SHA1, 6);
    private final DefaultSecretGenerator secretGenerator = new DefaultSecretGenerator();
    private final RecoveryCodeGenerator recoveryCodeGenerator = new RecoveryCodeGenerator();
    private final QrGenerator qrGenerator = new ZxingPngQrGenerator();

    public MfaService(MfaChallengeRepository challengeRepository,
            MfaRecoveryCodeRepository recoveryCodeRepository, UserRepository userRepository,
            MfaSecretEncryptor secretEncryptor, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.challengeRepository = challengeRepository;
        this.recoveryCodeRepository = recoveryCodeRepository;
        this.userRepository = userRepository;
        this.secretEncryptor = secretEncryptor;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    @Transactional
    public AuthFlowResponse startAuthentication(User user) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        challengeRepository.deleteByExpiresAtBefore(now);
        MfaChallengePurpose purpose = user.isMfaEnabled()
                ? MfaChallengePurpose.LOGIN : MfaChallengePurpose.ENROLL;
        return createChallenge(user, purpose);
    }

    @Transactional(noRollbackFor = InvalidMfaException.class)
    public MfaEnrollmentResponse beginEnrollment(String challengeId) {
        MfaChallenge challenge = getChallenge(challengeId, MfaChallengePurpose.ENROLL);
        String encryptedSecret = challenge.getPendingSecret();
        String secret;
        if (encryptedSecret == null) {
            secret = secretGenerator.generate();
            challenge.setPendingSecret(secretEncryptor.encrypt(secret));
            challengeRepository.save(challenge);
        } else {
            secret = secretEncryptor.decrypt(encryptedSecret);
        }

        try {
            QrData qrData = new QrData.Builder()
                    .label(challenge.getUser().getEmail())
                    .secret(secret)
                    .issuer(ISSUER)
                    .algorithm(HashingAlgorithm.SHA1)
                    .digits(6)
                    .period(TOTP_PERIOD_SECONDS)
                    .build();
            byte[] qr = qrGenerator.generate(qrData);
            return new MfaEnrollmentResponse(challengeId, qrData.getUri(),
                    getDataUriForImage(qr, qrGenerator.getImageMimeType()), secret);
        } catch (Exception ex) {
            throw new IllegalStateException("Could not generate MFA enrollment QR code", ex);
        }
    }

    @Transactional(noRollbackFor = InvalidMfaException.class)
    public MfaCompletionResponse completeEnrollment(String challengeId, String code) {
        MfaChallenge challenge = getChallenge(challengeId, MfaChallengePurpose.ENROLL);
        if (challenge.getPendingSecret() == null) {
            throw new InvalidMfaException();
        }
        User user = userRepository.findByIdForUpdate(challenge.getUser().getId())
                .orElseThrow(InvalidMfaException::new);
        String secret = secretEncryptor.decrypt(challenge.getPendingSecret());
        OptionalLong matchedStep = findMatchingStep(secret, code);
        if (matchedStep.isEmpty()) {
            rejectAttempt(challenge);
        }

        user.setEncryptedMfaSecret(challenge.getPendingSecret());
        user.setMfaEnabled(true);
        user.setMfaLastUsedStep(matchedStep.getAsLong());
        userRepository.save(user);
        List<String> recoveryCodes = replaceRecoveryCodes(user);
        challengeRepository.delete(challenge);
        return issueCompletion(user, recoveryCodes);
    }

    @Transactional(noRollbackFor = InvalidMfaException.class)
    public MfaCompletionResponse verifyLoginCode(String challengeId, String code) {
        MfaChallenge challenge = getChallenge(challengeId, MfaChallengePurpose.LOGIN);
        User user = lockChallengeUser(challenge);
        if (!user.isMfaEnabled() || user.getEncryptedMfaSecret() == null) {
            rejectAttempt(challenge);
        }
        String secret = secretEncryptor.decrypt(user.getEncryptedMfaSecret());
        OptionalLong matchedStep = findMatchingStep(secret, code);
        if (matchedStep.isEmpty() || matchedStep.getAsLong() <= user.getMfaLastUsedStep()) {
            rejectAttempt(challenge);
        }

        user.setMfaLastUsedStep(matchedStep.getAsLong());
        userRepository.save(user);
        challengeRepository.delete(challenge);
        return issueCompletion(user, List.of());
    }

    @Transactional(noRollbackFor = InvalidMfaException.class)
    public AuthFlowResponse verifyRecoveryCode(String challengeId, String recoveryCode) {
        MfaChallenge challenge = getChallenge(challengeId, MfaChallengePurpose.LOGIN);
        User user = lockChallengeUser(challenge);
        if (!user.isMfaEnabled()) {
            rejectAttempt(challenge);
        }

        MfaRecoveryCode matchedCode = null;
        for (MfaRecoveryCode stored : recoveryCodeRepository.findByUser_IdAndUsedFalse(user.getId())) {
            if (passwordEncoder.matches(recoveryCode, stored.getCodeHash())) {
                matchedCode = stored;
                break;
            }
        }
        if (matchedCode == null) {
            rejectAttempt(challenge);
        }
        matchedCode.setUsed(true);
        recoveryCodeRepository.save(matchedCode);
        user.setMfaEnabled(false);
        user.setEncryptedMfaSecret(null);
        user.setMfaLastUsedStep(-1);
        userRepository.save(user);
        challengeRepository.delete(challenge);
        return createChallenge(user, MfaChallengePurpose.ENROLL);
    }

    @Transactional(noRollbackFor = InvalidMfaException.class)
    public AuthFlowResponse beginReEnrollment(Long userId, String code) {
        User user = userRepository.findByIdForUpdate(userId).orElseThrow(InvalidMfaException::new);
        if (!user.isMfaEnabled() || user.getEncryptedMfaSecret() == null) {
            throw new InvalidMfaException();
        }
        String secret = secretEncryptor.decrypt(user.getEncryptedMfaSecret());
        OptionalLong matchedStep = findMatchingStep(secret, code);
        if (matchedStep.isEmpty() || matchedStep.getAsLong() <= user.getMfaLastUsedStep()) {
            throw new InvalidMfaException();
        }
        user.setMfaLastUsedStep(matchedStep.getAsLong());
        userRepository.save(user);
        return createChallenge(user, MfaChallengePurpose.ENROLL);
    }

    private MfaChallenge getChallenge(String challengeId, MfaChallengePurpose purpose) {
        if (challengeId == null || challengeId.isBlank()) {
            throw new InvalidMfaException();
        }
        MfaChallenge challenge = challengeRepository.findByHashForUpdate(hash(challengeId))
                .orElseThrow(InvalidMfaException::new);
        if (challenge.getPurpose() != purpose || challenge.getExpiresAt().isBefore(OffsetDateTime.now(ZoneOffset.UTC))
                || challenge.getFailedAttempts() >= MAX_ATTEMPTS) {
            throw new InvalidMfaException();
        }
        return challenge;
    }

    private AuthFlowResponse createChallenge(User user, MfaChallengePurpose purpose) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        String challengeId = newChallengeId();
        MfaChallenge challenge = new MfaChallenge();
        challenge.setChallengeHash(hash(challengeId));
        challenge.setUser(user);
        challenge.setPurpose(purpose);
        challenge.setCreatedAt(now);
        challenge.setExpiresAt(now.plus(CHALLENGE_LIFETIME));
        challenge.setFailedAttempts(0);
        challengeRepository.save(challenge);
        return new AuthFlowResponse(purpose == MfaChallengePurpose.ENROLL
                ? "MFA_SETUP_REQUIRED" : "MFA_REQUIRED", challengeId);
    }

    private User lockChallengeUser(MfaChallenge challenge) {
        return userRepository.findByIdForUpdate(challenge.getUser().getId())
                .orElseThrow(InvalidMfaException::new);
    }

    private void rejectAttempt(MfaChallenge challenge) {
        challenge.setFailedAttempts(challenge.getFailedAttempts() + 1);
        challengeRepository.save(challenge);
        throw new InvalidMfaException();
    }

    private OptionalLong findMatchingStep(String secret, String code) {
        if (code == null || !code.matches("[0-9]{6}")) {
            return OptionalLong.empty();
        }
        long currentStep = Instant.now().getEpochSecond() / TOTP_PERIOD_SECONDS;
        long matched = -1;
        byte[] submitted = code.getBytes(StandardCharsets.US_ASCII);
        for (long step = currentStep - 1; step <= currentStep + 1; step++) {
            try {
                byte[] expected = codeGenerator.generate(secret, step).getBytes(StandardCharsets.US_ASCII);
                if (MessageDigest.isEqual(expected, submitted)) {
                    matched = Math.max(matched, step);
                }
            } catch (CodeGenerationException ex) {
                throw new IllegalStateException("Could not verify TOTP code", ex);
            }
        }
        return matched < 0 ? OptionalLong.empty() : OptionalLong.of(matched);
    }

    private List<String> replaceRecoveryCodes(User user) {
        recoveryCodeRepository.deleteByUser_Id(user.getId());
        String[] generated = recoveryCodeGenerator.generateCodes(10);
        List<String> plaintext = new ArrayList<>(generated.length);
        for (String code : generated) {
            MfaRecoveryCode stored = new MfaRecoveryCode();
            stored.setUser(user);
            stored.setCodeHash(passwordEncoder.encode(code));
            stored.setUsed(false);
            recoveryCodeRepository.save(stored);
            plaintext.add(code);
        }
        return List.copyOf(plaintext);
    }

    private MfaCompletionResponse issueCompletion(User user, List<String> recoveryCodes) {
        String token = jwtUtil.generateToken(new UserDetailsImpl(user));
        return new MfaCompletionResponse(token, "Bearer", user.getId(), user.getEmail(), recoveryCodes);
    }

    private String newChallengeId() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
