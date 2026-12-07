package rs.ftn.sep.bank.dto;

import java.time.Instant;
import java.util.UUID;
import rs.ftn.sep.bank.model.PaymentRequestStatus;

public record QrPaymentResult(
        UUID paymentId,
        PaymentRequestStatus status,
        String failureReason,
        long amount,
        String currency,
        String globalTransactionId,
        Instant executedAt) {
}
