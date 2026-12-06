package com.app.bankingapi.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class MfaSecretEncryptor {

    private static final byte[] KEY_CONTEXT = "SmallBankingApp:MFA-secret:v1".getBytes(StandardCharsets.UTF_8);
    private static final int NONCE_LENGTH = 12;
    private final SecretKeySpec key;
    private final SecureRandom secureRandom = new SecureRandom();

    public MfaSecretEncryptor(@Value("${mfa.encryption-key}") String base64Key) {
        try {
            byte[] inputKey = Base64.getDecoder().decode(base64Key);
            if (inputKey.length < 32) {
                throw new IllegalArgumentException("MFA encryption key must contain at least 256 bits");
            }
            Mac hmac = Mac.getInstance("HmacSHA256");
            hmac.init(new SecretKeySpec(inputKey, "HmacSHA256"));
            this.key = new SecretKeySpec(hmac.doFinal(KEY_CONTEXT), "AES");
        } catch (IllegalArgumentException | GeneralSecurityException ex) {
            throw new IllegalArgumentException("MFA encryption key must be a valid Base64 value", ex);
        }
    }

    public String encrypt(String plaintext) {
        byte[] nonce = new byte[NONCE_LENGTH];
        secureRandom.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] output = Arrays.copyOf(nonce, nonce.length + ciphertext.length);
            System.arraycopy(ciphertext, 0, output, nonce.length, ciphertext.length);
            return Base64.getEncoder().encodeToString(output);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Could not encrypt MFA secret", ex);
        }
    }

    public String decrypt(String encoded) {
        byte[] input = Base64.getDecoder().decode(encoded);
        if (input.length <= NONCE_LENGTH) {
            throw new IllegalArgumentException("Invalid encrypted MFA secret");
        }
        try {
            byte[] nonce = Arrays.copyOfRange(input, 0, NONCE_LENGTH);
            byte[] ciphertext = Arrays.copyOfRange(input, NONCE_LENGTH, input.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, nonce));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Could not decrypt MFA secret", ex);
        }
    }
}
