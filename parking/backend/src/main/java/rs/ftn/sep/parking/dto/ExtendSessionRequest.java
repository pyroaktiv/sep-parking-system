package rs.ftn.sep.parking.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record ExtendSessionRequest(@Min(1) long displayedAmount, @NotBlank String currency) {
}
