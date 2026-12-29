package rs.ftn.sep.parking.dto;

import java.time.Instant;
import java.util.UUID;

public record PspPaymentStatus(
        UUID pspTransactionId,
        UUID merchantOrderId,
        String status,
        String failureReason,
        long amount,
        String currency,
        String paymentMethod,
        String globalTransactionId,
        Instant occurredAt) {

    public boolean isSuccess() {
        return "SUCCESS".equals(status);
    }

    public boolean isFinal() {
        return !"CREATED".equals(status) && !"PENDING".equals(status);
    }
}
