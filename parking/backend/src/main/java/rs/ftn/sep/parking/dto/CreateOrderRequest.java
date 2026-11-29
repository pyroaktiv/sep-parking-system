package rs.ftn.sep.parking.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record CreateOrderRequest(
        @NotNull UUID vehicleId,
        @NotNull UUID zoneId,
        @Min(1) int units,
        @Min(1) long displayedAmount,
        @NotBlank String currency) {
}
