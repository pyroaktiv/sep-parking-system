package rs.ftn.sep.psp.service;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;
import rs.ftn.sep.psp.config.PspProperties;

/**
 * Šifrovanje tajni koje se moraju pročitati (HMAC ključevi prodavaca i plug-inova): AES-256-GCM
 * ključem SECRETS_KEY iz Docker secret-a, koji nikad nije u bazi. Zapis je IV (12 B) i šifrat sa tagom.
 */
@Component
public class SecretCipher {

    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec key;

    public SecretCipher(PspProperties props) {
        byte[] raw = Base64.getDecoder().decode(props.secretsKey().trim());
        if (raw.length != 32) {
            throw new IllegalStateException("secrets_key mora biti 256-bitni ključ (base64)");
        }
        this.key = new SecretKeySpec(raw, "AES");
    }

    public byte[] encrypt(byte[] plain) {
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain);
            return ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public byte[] decrypt(byte[] stored) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, stored, 0, IV_LENGTH));
            return cipher.doFinal(stored, IV_LENGTH, stored.length - IV_LENGTH);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Nov 256-bitni HMAC ključ; prikazuje se samo jednom (kao base64), a čuva šifrovan. */
    public byte[] newKey() {
        byte[] secret = new byte[32];
        random.nextBytes(secret);
        return secret;
    }

    public static byte[] fromBase64(String base64) {
        return Base64.getDecoder().decode(base64.trim());
    }

    public static String toBase64(byte[] key) {
        return Base64.getEncoder().encodeToString(key);
    }
}
