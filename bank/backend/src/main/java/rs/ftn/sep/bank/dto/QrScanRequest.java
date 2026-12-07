package rs.ftn.sep.bank.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record QrScanRequest(@NotBlank @Size(max = 1000) String payload, UUID accountId) {
}
