package rs.ftn.sep.bank.dto;

import rs.ftn.sep.bank.model.PaymentRequestStatus;

public record PaymentResult(PaymentRequestStatus status, String failureReason, String redirectUrl) {
}
