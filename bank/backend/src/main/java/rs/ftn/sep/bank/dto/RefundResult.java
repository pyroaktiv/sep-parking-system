package rs.ftn.sep.bank.dto;

import java.time.Instant;

public record RefundResult(String refundId, Instant refundedAt) {
}
