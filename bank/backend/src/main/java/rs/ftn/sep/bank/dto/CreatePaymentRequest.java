package rs.ftn.sep.bank.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.time.Instant;
import rs.ftn.sep.bank.model.PaymentMethod;

public record CreatePaymentRequest(
        @NotBlank String merchantId,
        @NotNull PaymentMethod method,
        @Positive long amount,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String currency,
        @NotBlank @Pattern(regexp = "\\d{6}") String stan,
        @NotNull Instant pspTimestamp,
        @NotNull Instant expiresAt) {
}
