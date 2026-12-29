package rs.ftn.sep.parking.service;

import java.time.Instant;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.ftn.sep.parking.dto.PspPaymentStatus;
import rs.ftn.sep.parking.exception.ApiException;
import rs.ftn.sep.parking.model.OrderStatus;
import rs.ftn.sep.parking.model.ParkingOrder;
import rs.ftn.sep.parking.model.ParkingSession;
import rs.ftn.sep.parking.repository.ParkingOrderRepository;
import rs.ftn.sep.parking.repository.ParkingSessionRepository;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final ParkingOrderRepository orders;
    private final ParkingSessionRepository sessions;
    private final AuditService audit;

    @Transactional
    public void handlePaymentStatus(PspPaymentStatus status, String actorType, String actorId) {
        ParkingOrder order = orders.findById(status.merchantOrderId())
                .orElseThrow(() -> ApiException.notFound("Nalog"));

        if (order.getStatus() != OrderStatus.PENDING) {
            return;
        }
        if (!status.isSuccess()) {
            fail(order, status.failureReason() != null ? status.failureReason() : status.status(), actorType, actorId);
            return;
        }
        if (status.amount() != order.getAmount() || !order.getCurrency().equals(status.currency())) {
            fail(order, "AMOUNT_MISMATCH", actorType, actorId);
            return;
        }

        Instant paidAt = status.occurredAt() != null ? status.occurredAt() : Instant.now();
        ParkingSession session = new ParkingSession();
        session.setUser(order.getUser());
        session.setPlate(order.getPlate());
        session.setParkingArea(order.getParkingArea());
        session.setStartsAt(paidAt);
        session.setEndsAt(paidAt.plusSeconds(order.getUnits() * order.getUnitMinutes() * 60L));
        session.setRegularUnitsUsed(order.getUnits());
        sessions.save(session);

        order.setSession(session);
        order.setStatus(OrderStatus.PAID);
        order.setPaidAt(paidAt);
        order.setPaymentMethod(status.paymentMethod());
        order.setGlobalTransactionId(status.globalTransactionId());
        order.setPspTransactionId(status.pspTransactionId());

        audit.orderStatusChanged(actorType, actorId, order.getId().toString(), OrderStatus.PENDING, OrderStatus.PAID, null);
        audit.log(actorType, actorId, "SESSION_CREATED", "SESSION", session.getId().toString(),
                Map.of("orderId", order.getId(), "startsAt", session.getStartsAt().toString(),
                        "endsAt", session.getEndsAt().toString()));
    }

    private void fail(ParkingOrder order, String reason, String actorType, String actorId) {
        order.setStatus(OrderStatus.FAILED);
        order.setFailureReason(reason);
        audit.orderStatusChanged(actorType, actorId, order.getId().toString(), OrderStatus.PENDING, OrderStatus.FAILED, reason);
    }
}
