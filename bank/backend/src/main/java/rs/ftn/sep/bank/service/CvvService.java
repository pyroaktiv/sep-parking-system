package rs.ftn.sep.bank.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CvvService {

    private final SecretKeySpec cvk;

    public CvvService(@Value("${cvk}") String cvk) {
        this.cvk = new SecretKeySpec(Base64.getDecoder().decode(cvk.trim()), "HmacSHA256");
    }

    public String compute(String pan, int expiryMonth, int expiryYear) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(cvk);
            String input = pan + String.format("%02d%02d", expiryMonth, expiryYear % 100);
            byte[] digest = mac.doFinal(input.getBytes(StandardCharsets.US_ASCII));
            int value = ((digest[0] & 0xff) << 16 | (digest[1] & 0xff) << 8 | (digest[2] & 0xff)) % 1000;
            return String.format("%03d", value);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public boolean matches(String pan, int expiryMonth, int expiryYear, String cvv) {
        if (cvv == null || !cvv.matches("\\d{3}")) {
            return false;
        }
        byte[] expected = compute(pan, expiryMonth, expiryYear).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, cvv.getBytes(StandardCharsets.US_ASCII));
    }
}
