package rs.ftn.sep.bankplugin.dto;

import java.time.Instant;

public record BankRefund(String refundId, Instant refundedAt) {
}
