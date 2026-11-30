package rs.ftn.sep.bankplugin.dto;

import java.time.Instant;

public record BankCreateRequest(
        String merchantId,
        String method,
        long amount,
        String currency,
        String stan,
        Instant pspTimestamp,
        Instant expiresAt) {
}
