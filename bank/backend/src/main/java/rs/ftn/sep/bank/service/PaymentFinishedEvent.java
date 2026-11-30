package rs.ftn.sep.bank.service;

import java.util.UUID;

public record PaymentFinishedEvent(UUID paymentId) {
}
