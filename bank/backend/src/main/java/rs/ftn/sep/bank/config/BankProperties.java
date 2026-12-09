package rs.ftn.sep.bank.config;

import java.time.Duration;
import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("bank")
public record BankProperties(
        String publicUrl,
        String partnerKey,
        @DefaultValue("https://kurs.resenje.org/api/v1/currencies/{currency}/rates/today") String exchangeRateUrl,
        @DefaultValue("10m") Duration exchangeRateTtl) {

    public byte[] partnerKeyBytes() {
        return Base64.getDecoder().decode(partnerKey.trim());
    }
}
