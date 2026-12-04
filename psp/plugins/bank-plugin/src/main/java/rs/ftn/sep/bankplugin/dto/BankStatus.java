package rs.ftn.sep.bankplugin.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record BankStatus(
        String method,
        String paymentId,
        String stan,
        Instant pspTimestamp,
        String status,
        String failureReason,
        String globalTransactionId,
        Instant acquirerTimestamp,
        Long chargedAmount,
        String chargedCurrency,
        BigDecimal exchangeRate) {
}
