package rs.ftn.sep.parking.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;
import rs.ftn.sep.parking.model.ParkingAreaType;

public record ParkingAreaRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9_]{2,20}$") String code,
        @NotBlank @Size(max = 100) String name,
        @NotNull ParkingAreaType type,
        @Size(max = 200) String address,
        @NotNull @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String color,
        @Min(30) int regularUnitMinutes,
        @Min(1) long regularUnitPrice,
        @Min(1) int maxRegularUnits,
        @Min(30) int extendedUnitMinutes,
        @Min(1) long extendedUnitPrice,
        @Min(0) int maxExtendedUnits,
        @NotNull LocalTime billingStart,
        @NotNull LocalTime billingEnd) {
}
