package rs.ftn.sep.bank.dto;

import java.time.Instant;
import java.util.UUID;

public record PaymentRequestCreated(UUID paymentId, String paymentUrl, Instant expiresAt) {
}
