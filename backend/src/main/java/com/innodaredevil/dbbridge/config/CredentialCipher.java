package com.innodaredevil.dbbridge.config;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-256-GCM credential cipher with versioned key identifiers to support
 * zero-downtime key rotation.
 */
public final class CredentialCipher {
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH_BYTES = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String activeKeyId;
    private final Map<String, SecretKey> keys = new ConcurrentHashMap<>();

    public CredentialCipher(String activeKeyId, String activeKeyMaterial) {
        this(activeKeyId, activeKeyMaterial, null, null);
    }

    public CredentialCipher(
        String activeKeyId,
        String activeKeyMaterial,
        String previousKeyId,
        String previousKeyMaterial
    ) {
        if (activeKeyId == null || activeKeyId.isBlank() || activeKeyId.contains(":")) {
            throw new IllegalArgumentException("Active key id must be non-blank and omit ':'");
        }
        if (activeKeyMaterial == null || activeKeyMaterial.length() < 16) {
            throw new IllegalArgumentException(
                "Active key material must be at least 16 characters");
        }
        this.activeKeyId = activeKeyId.trim();
        this.keys.put(this.activeKeyId, deriveKey(activeKeyMaterial));
        if (previousKeyId != null && !previousKeyId.isBlank()
            && previousKeyMaterial != null && !previousKeyMaterial.isBlank()) {
            this.keys.put(previousKeyId.trim(), deriveKey(previousKeyMaterial));
        }
    }

    public String encrypt(String plaintext) {
        if (plaintext == null) {
            throw new IllegalArgumentException("Plaintext credential is required");
        }
        byte[] iv = new byte[IV_LENGTH_BYTES];
        RANDOM.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keys.get(activeKeyId),
                new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            Base64.Encoder encoder = Base64.getEncoder();
            return activeKeyId + ":" + encoder.encodeToString(iv)
                + ":" + encoder.encodeToString(ciphertext);
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("Credential encryption failed", error);
        }
    }

    public String decrypt(String envelope) {
        if (envelope == null || envelope.isBlank()) {
            throw new IllegalArgumentException("Encrypted credential envelope is required");
        }
        String[] parts = envelope.split(":", 3);
        if (parts.length != 3) {
            throw new IllegalArgumentException("Malformed encrypted credential envelope");
        }
        SecretKey key = keys.get(parts[0]);
        if (key == null) {
            throw new IllegalStateException("Unknown credential encryption key id: " + parts[0]);
        }
        try {
            Base64.Decoder decoder = Base64.getDecoder();
            byte[] iv = decoder.decode(parts[1]);
            byte[] ciphertext = decoder.decode(parts[2]);
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException error) {
            throw new IllegalStateException("Credential decryption failed", error);
        }
    }

    public String rotate(String envelope) {
        String plaintext = decrypt(envelope);
        if (envelope.startsWith(activeKeyId + ":")) {
            return envelope;
        }
        return encrypt(plaintext);
    }

    private static SecretKey deriveKey(String material) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = sha256.digest(material.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(keyBytes, "AES");
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("SHA-256 unavailable", error);
        }
    }
}
