package rs.ftn.sep.bank.dto;

import java.time.Instant;
import java.util.UUID;

public record QrPreviewResponse(
        UUID paymentId,
        String recipientName,
        String recipientAccount,
        long amount,
        String currency,
        String purpose,
        String reference,
        Instant expiresAt) {
}
