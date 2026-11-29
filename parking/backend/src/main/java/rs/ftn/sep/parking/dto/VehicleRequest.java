package rs.ftn.sep.parking.dto;

import jakarta.validation.constraints.NotBlank;

public record VehicleRequest(@NotBlank String plate) {
}
