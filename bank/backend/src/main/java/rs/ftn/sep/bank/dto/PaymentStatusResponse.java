package rs.ftn.sep.bank.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import rs.ftn.sep.bank.model.PaymentMethod;
import rs.ftn.sep.bank.model.PaymentRequestStatus;

public record PaymentStatusResponse(
        PaymentMethod method,
        UUID paymentId,
        String stan,
        Instant pspTimestamp,
        PaymentRequestStatus status,
        String failureReason,
        String globalTransactionId,
        Instant acquirerTimestamp,
        Long chargedAmount,
        String chargedCurrency,
        BigDecimal exchangeRate) {
}
