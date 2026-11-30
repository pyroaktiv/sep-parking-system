package rs.ftn.sep.psp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("psp")
public record PspProperties(String checkoutUrl, String secretsKey, String adminInitialPassword, Seed seed) {

    public record Seed(
            String parkingMerchantCode,
            String parkingApiKey,
            String parkingBackendUrl,
            String parkingPublicUrl,
            String bankPluginUrl,
            String bankMerchantId,
            String pluginCardKey,
            String pluginQrKey) {
    }
}
