package com.campusbooking.util;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Utility for salted PBKDF2WithHmacSHA256 password hashing and constant-time verification.
 * Stored format: {@code pbkdf2_sha256$<iterations>$<base64Salt>$<base64Hash>}.
 */
public final class PasswordUtil {

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String PREFIX = "pbkdf2_sha256";
    private static final int ITERATIONS = 600_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {
        // Utility class
    }

    /**
     * Hashes the given password with a fresh random salt and clears {@code password} in {@code finally}.
     */
    public static String hash(char[] password) {
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("Password must not be empty.");
        }
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);

        PBEKeySpec spec = null;
        try {
            spec = new PBEKeySpec(password, salt, ITERATIONS, KEY_BITS);
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            byte[] derived = factory.generateSecret(spec).getEncoded();

            return PREFIX + "$" + ITERATIONS + "$"
                    + Base64.getEncoder().encodeToString(salt) + "$"
                    + Base64.getEncoder().encodeToString(derived);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing failed.", e);
        } finally {
            if (spec != null) {
                spec.clearPassword();
            }
            Arrays.fill(password, '\0');
        }
    }

    /**
     * Verifies {@code password} against {@code storedHash} using constant-time comparison.
     * Clears {@code password} in {@code finally}. Malformed hashes safely return {@code false}.
     */
    public static boolean verify(char[] password, String storedHash) {
        if (password == null) {
            return false;
        }
        PBEKeySpec spec = null;
        try {
            if (password.length == 0 || storedHash == null || storedHash.isEmpty()) {
                return false;
            }
            String[] parts = storedHash.split("\\$");
            if (parts.length != 4 || !PREFIX.equals(parts[0])) {
                return false;
            }

            int iterations = Integer.parseInt(parts[1]);
            if (iterations <= 0) {
                return false;
            }

            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expectedHash = Base64.getDecoder().decode(parts[3]);
            if (salt.length == 0 || expectedHash.length == 0) {
                return false;
            }

            spec = new PBEKeySpec(password, salt, iterations, expectedHash.length * 8);
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            byte[] actualHash = factory.generateSecret(spec).getEncoded();

            return MessageDigest.isEqual(expectedHash, actualHash);
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            // Malformed iteration count, invalid Base64, or crypto error -> fail safely.
            return false;
        } finally {
            if (spec != null) {
                spec.clearPassword();
            }
            Arrays.fill(password, '\0');
        }
    }
}
