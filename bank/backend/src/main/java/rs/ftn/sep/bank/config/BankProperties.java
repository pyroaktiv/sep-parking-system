package rs.ftn.sep.bank.config;

import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("bank")
public record BankProperties(String publicUrl, String partnerKey) {

    public byte[] partnerKeyBytes() {
        return Base64.getDecoder().decode(partnerKey.trim());
    }
}
