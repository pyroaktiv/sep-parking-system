package rs.ftn.sep.parking.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import rs.ftn.sep.parking.client.PspClient;
import rs.ftn.sep.parking.dto.CreateOrderRequest;
import rs.ftn.sep.parking.dto.PspInitResponse;
import rs.ftn.sep.parking.dto.QuoteResponse;
import rs.ftn.sep.parking.exception.ApiException;
import rs.ftn.sep.parking.model.OrderStatus;
import rs.ftn.sep.parking.model.OrderType;
import rs.ftn.sep.parking.model.ParkingOrder;
import rs.ftn.sep.parking.model.UnitKind;
import rs.ftn.sep.parking.model.Vehicle;
import rs.ftn.sep.parking.model.Zone;
import rs.ftn.sep.parking.repository.ParkingOrderRepository;
import rs.ftn.sep.parking.repository.ParkingSessionRepository;
import rs.ftn.sep.parking.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final ParkingOrderRepository orders;
    private final ParkingSessionRepository sessions;
    private final UserRepository users;
    private final ZoneService zoneService;
    private final VehicleService vehicleService;
    private final PspClient pspClient;

    public ParkingOrder create(UUID userId, CreateOrderRequest request) {
        Zone zone = zoneService.get(request.zoneId());
        Vehicle vehicle = vehicleService.get(userId, request.vehicleId());
        QuoteResponse quote = zoneService.quote(zone, request.units());

        if (!quote.billingOpen()) {
            throw ApiException.badRequest("OUTSIDE_BILLING_HOURS", "Van radnog vremena naplate plaćanje nije moguće.");
        }
        if (quote.amount() != request.displayedAmount() || !quote.currency().equals(request.currency())) {
            throw ApiException.conflict("PRICE_CHANGED", "Cena je u međuvremenu promenjena.");
        }
        if (sessions.existsByVehicleIdAndZoneIdAndEndsAtAfter(vehicle.getId(), zone.getId(), Instant.now())) {
            throw ApiException.conflict("ACTIVE_SESSION_EXISTS", "Vozilo već ima aktivnu sesiju u ovoj zoni.");
        }
        if (orders.existsByVehicleIdAndZoneIdAndStatus(vehicle.getId(), zone.getId(), OrderStatus.PENDING)) {
            throw ApiException.conflict("ORDER_IN_PROGRESS", "Za ovo vozilo i zonu plaćanje je već u toku.");
        }

        ParkingOrder order = new ParkingOrder();
        order.setUser(users.getReferenceById(userId));
        order.setVehicle(vehicle);
        order.setZone(zone);
        order.setType(OrderType.INITIAL);
        order.setUnitKind(UnitKind.REGULAR);
        order.setUnits(quote.units());
        order.setUnitMinutes(zone.getRegularUnitMinutes());
        order.setUnitPrice(zone.getRegularUnitPrice());
        order.setAmount(quote.amount());
        order.setCurrency(quote.currency());
        order = orders.save(order);

        String description = zone.getName() + " · " + vehicle.getPlate() + " · " + quote.minutes() + " min";
        try {
            PspInitResponse response = pspClient.initPayment(order, description);
            order.setPspTransactionId(response.pspTransactionId());
            order.setCheckoutUrl(response.checkoutUrl());
            return orders.save(order);
        } catch (RestClientException e) {
            order.setStatus(OrderStatus.FAILED);
            order.setFailureReason("PSP_UNAVAILABLE");
            orders.save(order);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "PSP_UNAVAILABLE",
                    "Servis za plaćanje trenutno nije dostupan.");
        }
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
