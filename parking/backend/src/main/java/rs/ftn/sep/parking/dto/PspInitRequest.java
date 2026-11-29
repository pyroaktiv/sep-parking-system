package rs.ftn.sep.parking.dto;

import java.time.Instant;
import java.util.UUID;

public record PspInitRequest(
        UUID merchantOrderId,
        Instant merchantTimestamp,
        long amount,
        String currency,
        String description,
        Instant expiresAt) {
}
