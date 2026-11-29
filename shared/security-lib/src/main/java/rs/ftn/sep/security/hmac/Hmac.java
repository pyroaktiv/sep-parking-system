package rs.ftn.sep.security.hmac;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class Hmac {

    public static final String HEADER_CLIENT_ID = "X-Client-Id";
    public static final String HEADER_TIMESTAMP = "X-Timestamp";
    public static final String HEADER_SIGNATURE = "X-Signature";

    private static final Duration MAX_SKEW = Duration.ofMinutes(5);

    private Hmac() {
    }

    public static String sign(byte[] key, String method, String path, String timestamp, byte[] body) {
        String canonical = method.toUpperCase() + "\n" + path + "\n" + timestamp + "\n" + sha256Hex(body);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return Base64.getEncoder().encodeToString(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean verify(byte[] key, String method, String path, String timestamp, byte[] body, String signature) {
        if (key == null || timestamp == null || signature == null) {
            return false;
        }
        try {
            if (Duration.between(Instant.parse(timestamp), Instant.now()).abs().compareTo(MAX_SKEW) > 0) {
                return false;
            }
        } catch (Exception e) {
            return false;
        }
        String expected = sign(key, method, path, timestamp, body);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII), signature.getBytes(StandardCharsets.US_ASCII));
    }

    private static String sha256Hex(byte[] body) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body == null ? new byte[0] : body));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
