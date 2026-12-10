package rs.ftn.sep.parking.dto;

import java.time.LocalTime;
import java.util.UUID;
import rs.ftn.sep.parking.model.ParkingArea;
import rs.ftn.sep.parking.model.ParkingAreaType;

public record ParkingAreaResponse(
        UUID id,
        String code,
        String name,
        ParkingAreaType type,
        String address,
        String color,
        String currency,
        int regularUnitMinutes,
        long regularUnitPrice,
        int maxRegularUnits,
        int extendedUnitMinutes,
        long extendedUnitPrice,
        int maxExtendedUnits,
        LocalTime billingStart,
        LocalTime billingEnd,
        boolean billingOpen) {

    public static ParkingAreaResponse from(ParkingArea z, boolean billingOpen) {
        return new ParkingAreaResponse(z.getId(), z.getCode(), z.getName(), z.getType(), z.getAddress(), z.getColor(), z.getCurrency(),
                z.getRegularUnitMinutes(), z.getRegularUnitPrice(), z.getMaxRegularUnits(),
                z.getExtendedUnitMinutes(), z.getExtendedUnitPrice(), z.getMaxExtendedUnits(),
                z.getBillingStart(), z.getBillingEnd(), billingOpen);
    }
}
