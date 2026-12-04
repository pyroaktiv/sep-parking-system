package rs.ftn.sep.bank.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record QrPageResponse(
        UUID paymentId,
        String payload,
        String merchantName,
        String accountNumber,
        long amount,
        String currency,
        long chargedAmount,
        String chargedCurrency,
        BigDecimal exchangeRate,
        Instant expiresAt) {
}
