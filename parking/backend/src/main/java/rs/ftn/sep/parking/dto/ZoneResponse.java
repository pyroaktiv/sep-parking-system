package rs.ftn.sep.parking.dto;

import java.time.LocalTime;
import java.util.UUID;
import rs.ftn.sep.parking.model.Zone;
import rs.ftn.sep.parking.model.ZoneType;

public record ZoneResponse(
        UUID id,
        String code,
        String name,
        ZoneType type,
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

    public static ZoneResponse from(Zone z, boolean billingOpen) {
        return new ZoneResponse(z.getId(), z.getCode(), z.getName(), z.getType(), z.getAddress(), z.getColor(), z.getCurrency(),
                z.getRegularUnitMinutes(), z.getRegularUnitPrice(), z.getMaxRegularUnits(),
                z.getExtendedUnitMinutes(), z.getExtendedUnitPrice(), z.getMaxExtendedUnits(),
                z.getBillingStart(), z.getBillingEnd(), billingOpen);
    }
}
