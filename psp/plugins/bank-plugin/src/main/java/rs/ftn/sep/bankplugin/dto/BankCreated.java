package rs.ftn.sep.bankplugin.dto;

import java.time.Instant;

public record BankCreated(String paymentId, String paymentUrl, Instant expiresAt) {
}
