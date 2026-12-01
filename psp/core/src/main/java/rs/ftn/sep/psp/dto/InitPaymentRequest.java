package rs.ftn.sep.psp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Korak 1 (Tabela 1). MERCHANT_ID je zaglavlje X-Client-Id, API_KEY je tajna kojom je zahtev potpisan,
 * a SUCCESS/FAILED/ERROR_URL PSP već ima iz podešavanja prodavca (stavka 1b).
 */
public record InitPaymentRequest(
        @NotBlank @Size(max = 64) String merchantOrderId,
        @NotNull Instant merchantTimestamp,
        @Positive long amount,
        @NotNull @Pattern(regexp = "[A-Z]{3}") String currency,
        @Size(max = 140) String description,
        @NotNull Instant expiresAt) {
}
