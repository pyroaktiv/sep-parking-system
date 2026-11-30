package rs.ftn.sep.plugin.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.util.Map;

public record PluginResult(
        String externalId,
        PluginResultStatus status,
        String paymentRef,
        Instant occurredAt,
        String globalTransactionId,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigInteger chargedAmount,
        String chargedCurrency,
        BigDecimal exchangeRate,
        Map<String, Object> methodData,
        String failureReason) {
}
