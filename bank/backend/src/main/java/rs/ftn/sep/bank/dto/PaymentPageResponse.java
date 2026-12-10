package rs.ftn.sep.bank.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import rs.ftn.sep.bank.model.PaymentMethod;
import rs.ftn.sep.bank.model.PaymentRequestStatus;

public record PaymentPageResponse(
        UUID paymentId,
        PaymentMethod method,
        String merchantName,
        long amount,
        String currency,
        Instant expiresAt,
        PaymentRequestStatus status,
        String redirectUrl,
        Long chargedAmount,
        String chargedCurrency,
        BigDecimal exchangeRate) {
}
