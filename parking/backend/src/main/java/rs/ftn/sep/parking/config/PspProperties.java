package rs.ftn.sep.parking.config;

import java.time.Duration;
import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("psp")
public record PspProperties(String baseUrl, String merchantId, String hmacKey, Duration orderTtl) {

    public byte[] hmacKeyBytes() {
        return Base64.getDecoder().decode(hmacKey.trim());
    }
}
