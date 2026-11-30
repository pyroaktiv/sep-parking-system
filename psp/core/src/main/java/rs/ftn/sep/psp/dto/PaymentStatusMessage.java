package rs.ftn.sep.psp.dto;

import java.time.Instant;
import java.util.UUID;
import rs.ftn.sep.psp.model.PaymentTransaction;

/** Korak 4: webhook prema prodavcu; isti sadržaj vraća i provera statusa (5.2, tačka 6). */
public record PaymentStatusMessage(
        UUID pspTransactionId,
        String merchantOrderId,
        String status,
        String failureReason,
        long amount,
        String currency,
        String paymentMethod,
        String globalTransactionId,
        Instant occurredAt) {

    public static PaymentStatusMessage from(PaymentTransaction t) {
        return new PaymentStatusMessage(
                t.getId(),
                t.getMerchantOrderId(),
                t.getStatus().name(),
                t.getFailureReason(),
                t.getAmount(),
                t.getCurrency(),
                t.getPaymentMethod() == null ? null : t.getPaymentMethod().getCode(),
                t.getGlobalTransactionId(),
                t.getOccurredAt());
    }
}
