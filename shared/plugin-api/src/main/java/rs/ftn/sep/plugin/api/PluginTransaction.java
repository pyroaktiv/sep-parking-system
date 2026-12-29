package rs.ftn.sep.plugin.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigInteger;
import java.time.Instant;
import java.util.Map;

public record PluginTransaction(
        String transactionId,
        String status,
        long amount,
        String currency,
        String description,
        Instant expiresAt,
        String stan,
        Instant pspTimestamp,
        String externalId,
        String globalTransactionId,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigInteger chargedAmount,
        String chargedCurrency,
        Map<String, Object> methodData,
        Map<String, String> settings) {
}
