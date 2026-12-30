package rs.ftn.sep.parking.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import rs.ftn.sep.parking.client.PspClient;
import rs.ftn.sep.parking.config.PspProperties;
import rs.ftn.sep.parking.dto.CreateOrderRequest;
import rs.ftn.sep.parking.dto.PspInitResponse;
import rs.ftn.sep.parking.dto.QuoteResponse;
import rs.ftn.sep.parking.exception.ApiException;
import rs.ftn.sep.parking.model.OrderStatus;
import rs.ftn.sep.parking.model.OrderType;
import rs.ftn.sep.parking.model.ParkingOrder;
import rs.ftn.sep.parking.model.Plate;
import rs.ftn.sep.parking.model.UnitKind;
import rs.ftn.sep.parking.model.ParkingArea;
import rs.ftn.sep.parking.repository.ParkingOrderRepository;
import rs.ftn.sep.parking.repository.ParkingSessionRepository;
import rs.ftn.sep.parking.repository.AppUserRepository;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final ParkingOrderRepository orders;
    private final ParkingSessionRepository sessions;
    private final AppUserRepository users;
    private final ParkingAreaService parkingAreaService;
    private final PspClient pspClient;
    private final PspProperties pspProperties;
    private final AuditService audit;
    private final TransactionTemplate tx;

    public ParkingOrder create(UUID userId, CreateOrderRequest request) {
        ParkingArea parkingArea = parkingAreaService.get(request.zoneId());
        String plate = Plate.normalize(request.plate());
        QuoteResponse quote = parkingAreaService.quote(parkingArea, request.units());

        if (!quote.billingOpen()) {
            throw ApiException.badRequest("OUTSIDE_BILLING_HOURS", "Van radnog vremena naplate plaćanje nije moguće.");
        }
        if (quote.amount() != request.displayedAmount() || !quote.currency().equals(request.currency())) {
            throw ApiException.conflict("PRICE_CHANGED", "Cena je u međuvremenu promenjena.");
        }
        if (sessions.existsByPlateAndParkingAreaIdAndEndsAtAfter(plate, parkingArea.getId(), Instant.now())) {
            throw ApiException.conflict("ACTIVE_SESSION_EXISTS", "Parking za ovo vozilo u ovoj zoni je već plaćen.");
        }
        if (orders.existsByPlateAndParkingAreaIdAndStatus(plate, parkingArea.getId(), OrderStatus.PENDING)) {
            throw orderInProgress();
        }

        ParkingOrder order = new ParkingOrder();
        order.setUser(users.getReferenceById(userId));
        order.setPlate(plate);
        order.setParkingArea(parkingArea);
        order.setType(OrderType.INITIAL);
        order.setUnitKind(UnitKind.REGULAR);
        order.setUnits(quote.units());
        order.setUnitMinutes(parkingArea.getRegularUnitMinutes());
        order.setUnitPrice(parkingArea.getRegularUnitPrice());
        order.setAmount(quote.amount());
        order.setCurrency(quote.currency());
        order.setExpiresAt(Instant.now().truncatedTo(ChronoUnit.SECONDS).plus(pspProperties.orderTtl()));
        try {
            tx.executeWithoutResult(t -> saveNew(order));
        } catch (DataIntegrityViolationException e) {
            throw orderInProgress();
        }

        String description = parkingArea.getName() + " · " + plate + " · " + quote.minutes() + " min";
        return startPayment(order, description);
    }

    ParkingOrder startPayment(ParkingOrder order, String description) {
        try {
            PspInitResponse response = pspClient.initPayment(order, description);
            order.setPspTransactionId(response.pspTransactionId());
            order.setCheckoutUrl(response.checkoutUrl());
            return orders.save(order);
        } catch (HttpClientErrorException.TooManyRequests e) {
            fail(order, "PSP_UNAVAILABLE");
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PSP_UNAVAILABLE",
                    "Servis za plaćanje je trenutno preopterećen. Pokušajte ponovo.");
        } catch (HttpClientErrorException e) {
            fail(order, "ERROR");
            throw new ApiException(HttpStatus.BAD_GATEWAY, "PSP_REJECTED",
                    "Servis za plaćanje je odbio zahtev. Pokušajte ponovo kasnije.");
        } catch (RestClientException e) {
            fail(order, "PSP_UNAVAILABLE");
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PSP_UNAVAILABLE",
                    "Servis za plaćanje trenutno nije dostupan.");
        }
    }

    void saveNew(ParkingOrder order) {
        orders.saveAndFlush(order);
        audit.log("USER", order.getUser().getId().toString(), "ORDER_CREATED", "ORDER", order.getId().toString(),
                Map.of("type", order.getType(), "status", order.getStatus(), "amount", order.getAmount(), "currency", order.getCurrency()));
    }

    private void fail(ParkingOrder order, String reason) {
        tx.executeWithoutResult(t -> {
            order.setStatus(OrderStatus.FAILED);
            order.setFailureReason(reason);
            orders.save(order);
            audit.orderStatusChanged("USER", order.getUser().getId().toString(), order.getId().toString(),
                    OrderStatus.PENDING, OrderStatus.FAILED, reason);
        });
    }

    static ApiException orderInProgress() {
        return ApiException.conflict("ORDER_IN_PROGRESS", "Za ovo vozilo i zonu plaćanje je već u toku.");
    }

    public List<ParkingOrder> findAll(UUID userId) {
        return orders.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<ParkingOrder> findPending(UUID userId) {
        return orders.findByUserIdAndStatusOrderByCreatedAtDesc(userId, OrderStatus.PENDING);
    }

    public ParkingOrder get(UUID userId, UUID orderId) {
        return orders.findByIdAndUserId(orderId, userId).orElseThrow(() -> ApiException.notFound("Nalog"));
    }
}
