package rs.ftn.sep.parking.service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.ftn.sep.parking.dto.PspPaymentStatus;
import rs.ftn.sep.parking.exception.ApiException;
import rs.ftn.sep.parking.model.OrderStatus;
import rs.ftn.sep.parking.model.OrderType;
import rs.ftn.sep.parking.model.ParkingOrder;
import rs.ftn.sep.parking.model.ParkingSession;
import rs.ftn.sep.parking.model.RefundStatus;
import rs.ftn.sep.parking.model.UnitKind;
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

        if (!status.isFinal()) {
            return;
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            if (order.getStatus() == OrderStatus.FAILED && status.isSuccess() && order.getRefundStatus() == null) {
                recordPayment(order, status);
                requestRefund(order, "ORDER_ALREADY_FAILED", actorType, actorId);
            }
            return;
        }
        if (!status.isSuccess()) {
            fail(order, status.failureReason() != null ? status.failureReason() : status.status(), actorType, actorId);
            return;
        }
        if (status.amount() != order.getAmount() || !order.getCurrency().equals(status.currency())) {
            failPaid(order, status, "AMOUNT_MISMATCH", actorType, actorId);
            return;
        }

        if (order.getType() == OrderType.EXTENSION) {
            extendSession(order, status, actorType, actorId);
            return;
        }

        Instant paidAt = paidAt(status);
        Instant endsAt = paidAt.plusSeconds(order.getUnits() * order.getUnitMinutes() * 60L);
        if (!endsAt.isAfter(Instant.now())) {
            failPaid(order, status, "CONFIRMED_TOO_LATE", actorType, actorId);
            return;
        }
        ParkingSession session = new ParkingSession();
        session.setUser(order.getUser());
        session.setPlate(order.getPlate());
        session.setParkingArea(order.getParkingArea());
        session.setStartsAt(paidAt);
        session.setEndsAt(endsAt);
        session.setRegularUnitsUsed(order.getUnits());
        sessions.save(session);

        order.setSession(session);
        order.setStatus(OrderStatus.PAID);
        recordPayment(order, status);

        audit.orderStatusChanged(actorType, actorId, order.getId().toString(), OrderStatus.PENDING, OrderStatus.PAID, null);
        audit.log(actorType, actorId, "SESSION_CREATED", "SESSION", session.getId().toString(),
                Map.of("orderId", order.getId(), "startsAt", session.getStartsAt().toString(),
                        "endsAt", session.getEndsAt().toString()));
    }

    private void extendSession(ParkingOrder order, PspPaymentStatus status, String actorType, String actorId) {
        ParkingSession session = order.getSession();
        Instant oldEndsAt = session.getEndsAt();
        Instant newEndsAt = oldEndsAt.plusSeconds(order.getUnits() * order.getUnitMinutes() * 60L);
        if (!newEndsAt.isAfter(Instant.now())) {
            failPaid(order, status, "CONFIRMED_TOO_LATE", actorType, actorId);
            return;
        }
        session.setEndsAt(newEndsAt);
        session.setNotifiedAt(null);
        if (order.getUnitKind() == UnitKind.REGULAR) {
            session.setRegularUnitsUsed(session.getRegularUnitsUsed() + order.getUnits());
        } else {
            session.setExtendedUnitsUsed(session.getExtendedUnitsUsed() + order.getUnits());
        }

        order.setStatus(OrderStatus.PAID);
        recordPayment(order, status);

        audit.orderStatusChanged(actorType, actorId, order.getId().toString(), OrderStatus.PENDING, OrderStatus.PAID, null);
        audit.log(actorType, actorId, "SESSION_EXTENDED", "SESSION", session.getId().toString(),
                Map.of("orderId", order.getId(), "oldEndsAt", oldEndsAt.toString(), "newEndsAt", newEndsAt.toString()));
    }

    @Transactional
    public void handleMissingTransaction(UUID orderId, String actorId) {
        ParkingOrder order = orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Nalog"));
        if (order.getStatus() == OrderStatus.PENDING) {
            fail(order, "PSP_UNAVAILABLE", "SYSTEM", actorId);
        }
    }

    @Transactional
    public void refundAccepted(UUID orderId, String actorId) {
        ParkingOrder order = orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Nalog"));
        order.setRefundStatus(RefundStatus.ACCEPTED);
        audit.log("SYSTEM", actorId, "REFUND_ACCEPTED", "ORDER", orderId.toString(), null);
    }

    private void failPaid(ParkingOrder order, PspPaymentStatus status, String reason, String actorType, String actorId) {
        recordPayment(order, status);
        fail(order, reason, actorType, actorId);
        requestRefund(order, reason, actorType, actorId);
    }

    private void requestRefund(ParkingOrder order, String reason, String actorType, String actorId) {
        order.setRefundStatus(RefundStatus.REQUESTED);
        audit.log(actorType, actorId, "REFUND_REQUESTED", "ORDER", order.getId().toString(), Map.of("reason", reason));
    }

    private static void recordPayment(ParkingOrder order, PspPaymentStatus status) {
        order.setPaidAt(paidAt(status));
        order.setPaymentMethod(status.paymentMethod());
        order.setGlobalTransactionId(status.globalTransactionId());
        order.setPspTransactionId(status.pspTransactionId());
    }

    private static Instant paidAt(PspPaymentStatus status) {
        return status.occurredAt() != null ? status.occurredAt() : Instant.now();
    }

    private void fail(ParkingOrder order, String reason, String actorType, String actorId) {
        order.setStatus(OrderStatus.FAILED);
        order.setFailureReason(reason);
        audit.orderStatusChanged(actorType, actorId, order.getId().toString(), OrderStatus.PENDING, OrderStatus.FAILED, reason);
    }
}
