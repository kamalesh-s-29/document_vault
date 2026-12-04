package com.develoer.document_vault.crypto;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Envelope encryption.
 * Every file gets its own random AES-256 key (the "file key"). The file is encrypted with
 * AES-GCM, which also detects tampering. The file key is then encrypted ("wrapped") with the
 * master key from the VAULT_MASTER_KEY environment variable and stored next to the file record.
 */
@Service
public class CryptoService {

    public record EncryptedFile(byte[] cipherText, String ivBase64, String wrappedKeyBase64) {}

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int TAG_BITS = 128;
    private static final int IV_BYTES = 12;
    private static final int KEY_BYTES = 32;
    private static final int TAG_BYTES = TAG_BITS / 8;

    private final SecretKey masterKey;
    private final SecureRandom random = new SecureRandom();

    public CryptoService(@Value("${app.crypto.master-key}") String masterKeyBase64) {
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(masterKeyBase64.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("VAULT_MASTER_KEY is not valid base64", e);
        }
        if (keyBytes.length != KEY_BYTES) {
            throw new IllegalStateException("VAULT_MASTER_KEY must decode to exactly 32 bytes");
        }
        this.masterKey = new SecretKeySpec(keyBytes, "AES");
        Arrays.fill(keyBytes, (byte) 0);
    }

    public EncryptedFile encrypt(byte[] plainText) {
        byte[] fileKey = randomBytes(KEY_BYTES);
        byte[] iv = randomBytes(IV_BYTES);
        try {
            byte[] cipherText = aesGcm(Cipher.ENCRYPT_MODE, new SecretKeySpec(fileKey, "AES"), iv, plainText);
            String wrappedKey = wrapKey(fileKey);
            return new EncryptedFile(cipherText, Base64.getEncoder().encodeToString(iv), wrappedKey);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encryption failed", e);
        } finally {
            Arrays.fill(fileKey, (byte) 0);
        }
    }

    public byte[] decrypt(byte[] cipherText, String ivBase64, String wrappedKeyBase64) {
        byte[] fileKey = null;
        try {
            fileKey = unwrapKey(wrappedKeyBase64);
            byte[] iv = Base64.getDecoder().decode(ivBase64);
            return aesGcm(Cipher.DECRYPT_MODE, new SecretKeySpec(fileKey, "AES"), iv, cipherText);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("Decryption failed: the data was modified or the key is wrong", e);
        } finally {
            if (fileKey != null) {
                Arrays.fill(fileKey, (byte) 0);
            }
        }
    }

    // wrapped key = 12 byte IV + AES-GCM(masterKey, fileKey)
    private String wrapKey(byte[] fileKey) throws GeneralSecurityException {
        byte[] iv = randomBytes(IV_BYTES);
        byte[] encrypted = aesGcm(Cipher.ENCRYPT_MODE, masterKey, iv, fileKey);
        byte[] out = new byte[IV_BYTES + encrypted.length];
        System.arraycopy(iv, 0, out, 0, IV_BYTES);
        System.arraycopy(encrypted, 0, out, IV_BYTES, encrypted.length);
        return Base64.getEncoder().encodeToString(out);
    }

    private byte[] unwrapKey(String wrappedBase64) throws GeneralSecurityException {
        byte[] in = Base64.getDecoder().decode(wrappedBase64);
        if (in.length != IV_BYTES + KEY_BYTES + TAG_BYTES) {
            throw new GeneralSecurityException("Wrapped key has the wrong length");
        }
        byte[] iv = Arrays.copyOfRange(in, 0, IV_BYTES);
        byte[] encrypted = Arrays.copyOfRange(in, IV_BYTES, in.length);
        return aesGcm(Cipher.DECRYPT_MODE, masterKey, iv, encrypted);
    }

    private static byte[] aesGcm(int mode, SecretKey key, byte[] iv, byte[] data) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, iv));
        return cipher.doFinal(data);
    }

    private byte[] randomBytes(int length) {
        byte[] bytes = new byte[length];
        random.nextBytes(bytes);
        return bytes;
    }
}
