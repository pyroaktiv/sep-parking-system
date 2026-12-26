package rs.ftn.sep.cryptoplugin.config;

import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;

@ConfigurationProperties(prefix = "plugin")
public record PluginProperties(
        String publicUrl,
        String returnUrl,
        String pspCoreUrl,
        String key,
        String etherscanUrl,
        String etherscanApiKey,
        long chainId,
        String eurRateUrl,
        String ethRateUrl) {

    public static final String CRYPTO = "CRYPTO";

    public PluginProperties {
        Assert.hasText(etherscanApiKey, "Nedostaje tajna etherscan_api_key");
    }

    public byte[] keyBytes() {
        return Base64.getDecoder().decode(key.trim());
    }
}
