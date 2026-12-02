package rs.ftn.sep.parking.dto;

import java.time.Instant;
import java.util.UUID;
import rs.ftn.sep.parking.model.OrderStatus;
import rs.ftn.sep.parking.model.ParkingOrder;
import rs.ftn.sep.parking.model.ParkingSession;

public record OrderResponse(
        UUID id,
        OrderStatus status,
        String failureReason,
        UUID zoneId,
        String zoneName,
        String zoneColor,
        UUID vehicleId,
        String plate,
        int units,
        int minutes,
        long amount,
        String currency,
        String checkoutUrl,
        Instant expiresAt,
        String paymentMethod,
        String globalTransactionId,
        Instant createdAt,
        Instant paidAt,
        Instant sessionStartsAt,
        Instant sessionEndsAt) {

    public static OrderResponse from(ParkingOrder o) {
        ParkingSession s = o.getSession();
        boolean canContinue = o.getStatus() == OrderStatus.PENDING && o.getExpiresAt().isAfter(Instant.now());
        return new OrderResponse(o.getId(), o.getStatus(), o.getFailureReason(),
                o.getZone().getId(), o.getZone().getName(), o.getZone().getColor(),
                o.getVehicle().getId(), o.getVehicle().getPlate(),
                o.getUnits(), o.getUnits() * o.getUnitMinutes(), o.getAmount(), o.getCurrency(),
                canContinue ? o.getCheckoutUrl() : null, o.getExpiresAt(), o.getPaymentMethod(), o.getGlobalTransactionId(),
                o.getCreatedAt(), o.getPaidAt(),
                s == null ? null : s.getStartsAt(), s == null ? null : s.getEndsAt());
    }
}
