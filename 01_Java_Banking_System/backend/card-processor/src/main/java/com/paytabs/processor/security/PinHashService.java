package com.paytabs.processor.security;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Hashes and verifies card PINs using SHA-256 via Java's {@link MessageDigest}.
 * Production banking systems should layer salted PBKDF2/Argon2id or HSM-backed PIN blocks
 * on top of SHA-256 to resist offline brute-force attacks against low-entropy 4-digit PINs.
 */
@Service
public class PinHashService {

    public String hashPin(String rawPin) {
        if (rawPin == null) {
            throw new IllegalArgumentException("PIN must not be null");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encodedHash = digest.digest(rawPin.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(encodedHash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    public boolean matches(String rawPin, String storedPinHash) {
        if (rawPin == null || storedPinHash == null) {
            return false;
        }
        String candidateHash = hashPin(rawPin);
        return MessageDigest.isEqual(
                candidateHash.getBytes(StandardCharsets.UTF_8),
                storedPinHash.getBytes(StandardCharsets.UTF_8)
        );
    }
}
