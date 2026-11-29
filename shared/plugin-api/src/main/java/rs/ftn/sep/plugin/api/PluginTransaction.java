package rs.ftn.sep.plugin.api;

import java.time.Instant;
import java.util.Map;

public record PluginTransaction(
        String transactionId,
        long amount,
        String currency,
        String description,
        Instant expiresAt,
        String stan,
        Instant pspTimestamp,
        String externalId,
        Map<String, String> settings) {
}
