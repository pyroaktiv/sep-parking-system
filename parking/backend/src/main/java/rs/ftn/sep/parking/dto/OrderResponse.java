package rs.ftn.sep.parking.dto;

import java.time.Instant;
import java.util.UUID;
import rs.ftn.sep.parking.model.OrderStatus;
import rs.ftn.sep.parking.model.OrderType;
import rs.ftn.sep.parking.model.ParkingOrder;
import rs.ftn.sep.parking.model.ParkingSession;

public record OrderResponse(
        UUID id,
        OrderType type,
        OrderStatus status,
        String failureReason,
        UUID zoneId,
        String zoneName,
        String zoneColor,
        String plate,
        int units,
        int minutes,
        long amount,
        String currency,
        String checkoutUrl,
        Instant expiresAt,
        String paymentMethod,
        String globalTransactionId,
        boolean refunded,
        Instant createdAt,
        Instant paidAt,
        Instant sessionStartsAt,
        Instant sessionEndsAt) {

    public static OrderResponse from(ParkingOrder o) {
        ParkingSession s = o.getSession();
        boolean canContinue = o.getStatus() == OrderStatus.PENDING && o.getExpiresAt().isAfter(Instant.now());
        return new OrderResponse(o.getId(), o.getType(), o.getStatus(), o.getFailureReason(),
                o.getParkingArea().getId(), o.getParkingArea().getName(), o.getParkingArea().getColor(),
                o.getPlate(),
                o.getUnits(), o.getUnits() * o.getUnitMinutes(), o.getAmount(), o.getCurrency(),
                canContinue ? o.getCheckoutUrl() : null, o.getExpiresAt(), o.getPaymentMethod(), o.getGlobalTransactionId(),
                o.getRefundStatus() != null,
                o.getCreatedAt(), o.getPaidAt(),
                s == null ? null : s.getStartsAt(), s == null ? null : s.getEndsAt());
    }
}
