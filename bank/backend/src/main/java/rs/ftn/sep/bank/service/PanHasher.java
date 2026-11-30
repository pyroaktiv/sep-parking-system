package rs.ftn.sep.bank.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class PanHasher {

    private final SecretKeySpec key;

    public PanHasher(@Value("${pan_key_part_1}") String part1, @Value("${pan_key_part_2}") String part2) {
        byte[] a = Base64.getDecoder().decode(part1.trim());
        byte[] b = Base64.getDecoder().decode(part2.trim());
        if (a.length != 32 || b.length != 32) {
            throw new IllegalStateException("Komponente ključa za PAN moraju imati 256 bita");
        }
        byte[] combined = new byte[32];
        for (int i = 0; i < 32; i++) {
            combined[i] = (byte) (a[i] ^ b[i]);
        }
        this.key = new SecretKeySpec(combined, "HmacSHA256");
    }

    public byte[] hash(String pan) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return mac.doFinal(pan.getBytes(StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
