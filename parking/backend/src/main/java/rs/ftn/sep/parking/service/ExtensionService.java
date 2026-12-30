package rs.ftn.sep.parking.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import rs.ftn.sep.parking.config.PspProperties;
import rs.ftn.sep.parking.dto.ExtendSessionRequest;
import rs.ftn.sep.parking.dto.ExtensionOffer;
import rs.ftn.sep.parking.exception.ApiException;
import rs.ftn.sep.parking.model.OrderStatus;
import rs.ftn.sep.parking.model.OrderType;
import rs.ftn.sep.parking.model.ParkingArea;
import rs.ftn.sep.parking.model.ParkingOrder;
import rs.ftn.sep.parking.model.ParkingSession;
import rs.ftn.sep.parking.model.UnitKind;
import rs.ftn.sep.parking.repository.ParkingOrderRepository;
import rs.ftn.sep.parking.repository.ParkingSessionRepository;

@Service
@RequiredArgsConstructor
public class ExtensionService {

    private static final ZoneId LOCAL_TIME = ZoneId.of("Europe/Belgrade");
    private static final LocalTime LAST_MINUTE = LocalTime.of(23, 59);

    private final ParkingSessionRepository sessions;
    private final ParkingOrderRepository orders;
    private final ParkingAreaService parkingAreaService;
    private final OrderService orderService;
    private final PspProperties pspProperties;
    private final TransactionTemplate tx;

    public Optional<ExtensionOffer> findOffer(ParkingSession session) {
        return hasPendingOrder(session) ? Optional.empty() : calculateOffer(session);
    }

    public ParkingOrder create(UUID userId, UUID sessionId, ExtendSessionRequest request) {
        ParkingOrder order;
        try {
            order = tx.execute(t -> createOrder(userId, sessionId, request));
        } catch (DataIntegrityViolationException e) {
            throw OrderService.orderInProgress();
        }
        String description = order.getParkingArea().getName() + " · " + order.getPlate()
                + " · produženje " + order.getUnitMinutes() + " min";
        return orderService.startPayment(order, description);
    }

    private ParkingOrder createOrder(UUID userId, UUID sessionId, ExtendSessionRequest request) {
        ParkingSession session = sessions.findForUpdate(sessionId, userId)
                .orElseThrow(() -> ApiException.notFound("Sesija"));
        Instant now = Instant.now();
        Instant expiresAt = paymentDeadline(session, now);
        if (!expiresAt.isAfter(now)) {
            throw ApiException.conflict("SESSION_EXPIRED", "Parking je istekao, pa ne može da se produži.");
        }
        if (hasPendingOrder(session)) {
            throw OrderService.orderInProgress();
        }
        ExtensionOffer offer = calculateOffer(session).orElseThrow(() ->
                ApiException.conflict("EXTENSION_NOT_ALLOWED", "Ovaj parking trenutno ne može da se produži."));
        if (offer.amount() != request.displayedAmount() || !offer.currency().equals(request.currency())) {
            throw ApiException.conflict("PRICE_CHANGED", "Cena je u međuvremenu promenjena.");
        }

        ParkingOrder order = new ParkingOrder();
        order.setUser(session.getUser());
        order.setPlate(session.getPlate());
        order.setParkingArea(session.getParkingArea());
        order.setSession(session);
        order.setType(OrderType.EXTENSION);
        order.setUnitKind(offer.unitKind());
        order.setUnits(1);
        order.setUnitMinutes(offer.minutes());
        order.setUnitPrice(offer.amount());
        order.setAmount(offer.amount());
        order.setCurrency(offer.currency());
        order.setExpiresAt(expiresAt);
        orderService.saveNew(order);
        return order;
    }

    private Instant paymentDeadline(ParkingSession session, Instant now) {
        Instant regular = now.plus(pspProperties.orderTtl());
        Instant deadline = regular.isBefore(session.getEndsAt()) ? regular : session.getEndsAt();
        return deadline.truncatedTo(ChronoUnit.SECONDS);
    }

    private boolean hasPendingOrder(ParkingSession session) {
        return orders.existsByPlateAndParkingAreaIdAndStatus(
                session.getPlate(), session.getParkingArea().getId(), OrderStatus.PENDING);
    }

    private Optional<ExtensionOffer> calculateOffer(ParkingSession session) {
        ParkingArea area = session.getParkingArea();
        if (!area.isActive() || !session.getEndsAt().isAfter(Instant.now()) || !billingAllows(session)) {
            return Optional.empty();
        }
        if (session.getRegularUnitsUsed() < area.getMaxRegularUnits()) {
            return Optional.of(new ExtensionOffer(UnitKind.REGULAR, area.getRegularUnitMinutes(),
                    area.getRegularUnitPrice(), area.getCurrency()));
        }
        if (session.getExtendedUnitsUsed() < area.getMaxExtendedUnits()) {
            return Optional.of(new ExtensionOffer(UnitKind.EXTENDED, area.getExtendedUnitMinutes(),
                    area.getExtendedUnitPrice(), area.getCurrency()));
        }
        return Optional.empty();
    }

    private boolean billingAllows(ParkingSession session) {
        ParkingArea area = session.getParkingArea();
        if (area.getBillingStart().equals(LocalTime.MIDNIGHT) && !area.getBillingEnd().isBefore(LAST_MINUTE)) {
            return true;
        }
        Instant billingEnd = LocalDate.now(LOCAL_TIME).atTime(area.getBillingEnd()).atZone(LOCAL_TIME).toInstant();
        return parkingAreaService.isBillingOpen(area) && session.getEndsAt().isBefore(billingEnd);
    }
}
