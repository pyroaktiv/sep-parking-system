package rs.ftn.sep.bank.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("bank.qr")
public record QrProperties(
        @DefaultValue("221") String paymentCode,
        @DefaultValue("https://kurs.resenje.org/api/v1/currencies/{currency}/rates/today") String exchangeRateUrl,
        @DefaultValue("10m") Duration exchangeRateTtl,
        @DefaultValue("https://nbs.rs/QRcode/api/qr/v1/validate") String nbsValidatorUrl) {
}
