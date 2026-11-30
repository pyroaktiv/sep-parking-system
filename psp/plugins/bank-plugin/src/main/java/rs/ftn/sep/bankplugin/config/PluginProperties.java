package rs.ftn.sep.bankplugin.config;

import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "plugin")
public record PluginProperties(
        String publicUrl,
        String bankUrl,
        String pspCoreUrl,
        String bankPartnerCode,
        String cardKey,
        String qrKey,
        String bankPartnerKey) {

    public static final String CARD = "CARD";
    public static final String QR = "QR";

    public byte[] keyForMethod(String method) {
        if (CARD.equals(method)) {
            return decode(cardKey);
        }
        if (QR.equals(method)) {
            return decode(qrKey);
        }
        return null;
    }

    public byte[] bankPartnerKeyBytes() {
        return decode(bankPartnerKey);
    }

    private static byte[] decode(String key) {
        return key == null || key.isBlank() ? null : Base64.getDecoder().decode(key.trim());
    }
}
