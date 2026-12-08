package com.ponleu.security;

import com.ponleu.config.PersonalDataProperties;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class PersonalDataProtector {

    private static final String CIPHER = "AES/GCM/NoPadding";
    private static final String HMAC = "HmacSHA256";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec encryptionKey;
    private final SecretKeySpec hashKey;
    private final SecureRandom random = new SecureRandom();

    public PersonalDataProtector(PersonalDataProperties properties) {
        byte[] secret = properties.secret().getBytes(StandardCharsets.UTF_8);
        this.encryptionKey = new SecretKeySpec(derive(secret, "ponleu-personal-data-encryption"), "AES");
        this.hashKey = new SecretKeySpec(derive(secret, "ponleu-national-id-hash"), HMAC);
    }

    public byte[] encrypt(byte[] plain) {
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.ENCRYPT_MODE, encryptionKey, new GCMParameterSpec(TAG_BITS, iv));
            byte[] sealed = cipher.doFinal(plain);
            return ByteBuffer.allocate(IV_BYTES + sealed.length).put(iv).put(sealed).array();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Personal data could not be encrypted", exception);
        }
    }

    public byte[] decrypt(byte[] stored) {
        try {
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.DECRYPT_MODE, encryptionKey, new GCMParameterSpec(TAG_BITS, stored, 0, IV_BYTES));
            return cipher.doFinal(stored, IV_BYTES, stored.length - IV_BYTES);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Personal data could not be decrypted", exception);
        }
    }

    public byte[] encryptText(String text) {
        return text == null ? null : encrypt(text.getBytes(StandardCharsets.UTF_8));
    }

    public String decryptText(byte[] stored) {
        return stored == null ? null : new String(decrypt(stored), StandardCharsets.UTF_8);
    }

    public String nationalIdHash(String nationalId) {
        if (nationalId == null || nationalId.isBlank()) {
            return null;
        }
        String normalized = nationalId.replaceAll("[^0-9A-Za-z]", "").toUpperCase(Locale.ROOT);
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(hashKey);
            return HexFormat.of().formatHex(mac.doFinal(normalized.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("National ID could not be hashed", exception);
        }
    }

    private static byte[] derive(byte[] secret, String purpose) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(secret, HMAC));
            return mac.doFinal(purpose.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Key could not be derived", exception);
        }
    }
}
