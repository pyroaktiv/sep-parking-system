package rs.ftn.sep.bank.dto;

import java.math.BigDecimal;
import rs.ftn.sep.bank.model.PaymentRequestStatus;

public record PaymentResult(
        PaymentRequestStatus status,
        String failureReason,
        String redirectUrl,
        long amount,
        String currency,
        Long chargedAmount,
        String chargedCurrency,
        BigDecimal exchangeRate) {
}
