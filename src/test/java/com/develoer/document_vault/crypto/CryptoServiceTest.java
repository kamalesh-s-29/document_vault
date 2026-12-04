package com.develoer.document_vault.crypto;

import com.develoer.document_vault.crypto.CryptoService.EncryptedFile;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CryptoServiceTest {

    private static String newKey() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }

    @Test
    void encryptThenDecryptReturnsTheOriginalBytes() {
        CryptoService crypto = new CryptoService(newKey());
        byte[] plain = "my secret document".getBytes(StandardCharsets.UTF_8);

        EncryptedFile encrypted = crypto.encrypt(plain);
        byte[] result = crypto.decrypt(encrypted.cipherText(), encrypted.ivBase64(), encrypted.wrappedKeyBase64());

        assertArrayEquals(plain, result);
    }

    @Test
    void cipherTextDoesNotContainThePlainText() {
        CryptoService crypto = new CryptoService(newKey());
        byte[] plain = "hello vault hello vault hello vault".getBytes(StandardCharsets.UTF_8);

        EncryptedFile encrypted = crypto.encrypt(plain);

        assertFalse(new String(encrypted.cipherText(), StandardCharsets.ISO_8859_1).contains("hello vault"));
    }

    @Test
    void sameFileEncryptedTwiceGivesDifferentOutput() {
        CryptoService crypto = new CryptoService(newKey());
        byte[] plain = "same input".getBytes(StandardCharsets.UTF_8);

        EncryptedFile a = crypto.encrypt(plain);
        EncryptedFile b = crypto.encrypt(plain);

        assertNotEquals(a.ivBase64(), b.ivBase64());
        assertNotEquals(a.wrappedKeyBase64(), b.wrappedKeyBase64());
        assertFalse(Arrays.equals(a.cipherText(), b.cipherText()));
    }

    @Test
    void modifiedCipherTextIsRejected() {
        CryptoService crypto = new CryptoService(newKey());
        EncryptedFile encrypted = crypto.encrypt("do not touch".getBytes(StandardCharsets.UTF_8));
        byte[] tampered = encrypted.cipherText().clone();
        tampered[0] ^= 1;

        assertThrows(IllegalStateException.class,
                () -> crypto.decrypt(tampered, encrypted.ivBase64(), encrypted.wrappedKeyBase64()));
    }

    @Test
    void wrongMasterKeyCannotDecrypt() {
        EncryptedFile encrypted = new CryptoService(newKey()).encrypt("private".getBytes(StandardCharsets.UTF_8));
        CryptoService other = new CryptoService(newKey());

        assertThrows(IllegalStateException.class,
                () -> other.decrypt(encrypted.cipherText(), encrypted.ivBase64(), encrypted.wrappedKeyBase64()));
    }

    @Test
    void rejectsAMasterKeyOfTheWrongLength() {
        String shortKey = Base64.getEncoder().encodeToString(new byte[16]);
        assertThrows(IllegalStateException.class, () -> new CryptoService(shortKey));
    }

    @Test
    void handlesLargeFiles() {
        CryptoService crypto = new CryptoService(newKey());
        byte[] plain = new byte[5 * 1024 * 1024];
        new SecureRandom().nextBytes(plain);

        EncryptedFile encrypted = crypto.encrypt(plain);

        assertArrayEquals(plain,
                crypto.decrypt(encrypted.cipherText(), encrypted.ivBase64(), encrypted.wrappedKeyBase64()));
    }
}
