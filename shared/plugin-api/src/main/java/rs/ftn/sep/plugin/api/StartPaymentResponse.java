package rs.ftn.sep.plugin.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;

public record StartPaymentResponse(
        String redirectUrl,
        String externalId,
        Instant expiresAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigInteger chargedAmount,
        String chargedCurrency,
        BigDecimal exchangeRate) {
}
