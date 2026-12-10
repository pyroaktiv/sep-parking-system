package rs.ftn.sep.bank.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("bank.qr")
public record QrProperties(
        @DefaultValue("221") String paymentCode,
        @DefaultValue("https://nbs.rs/QRcode/api/qr/v1/validate") String nbsValidatorUrl) {
}
