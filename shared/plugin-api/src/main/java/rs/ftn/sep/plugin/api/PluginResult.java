package rs.ftn.sep.plugin.api;

import java.time.Instant;

public record PluginResult(
        String externalId,
        PluginResultStatus status,
        Instant occurredAt,
        String globalTransactionId,
        String failureReason) {
}
