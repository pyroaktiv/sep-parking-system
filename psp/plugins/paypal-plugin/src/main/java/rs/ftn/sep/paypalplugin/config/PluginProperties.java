package rs.ftn.sep.paypalplugin.config;

import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;

/** Podešavanja plug-ina; pristupni podaci za PayPal i HMAC ključ su Docker secrets. */
@ConfigurationProperties(prefix = "plugin")
public record PluginProperties(
        String publicUrl,
        String returnUrl,
        String pspCoreUrl,
        String key,
        String paypalUrl,
        String clientId,
        String clientSecret,
        String exchangeRateUrl) {

    public static final String PAYPAL = "PAYPAL";

    public PluginProperties {
        Assert.hasText(clientId, "Nedostaje tajna paypal_client_id");
        Assert.hasText(clientSecret, "Nedostaje tajna paypal_client_secret");
    }

    public byte[] keyBytes() {
        return Base64.getDecoder().decode(key.trim());
    }
}
