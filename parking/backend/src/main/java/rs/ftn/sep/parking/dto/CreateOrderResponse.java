package rs.ftn.sep.parking.dto;

import java.util.UUID;

public record CreateOrderResponse(UUID orderId, String checkoutUrl) {
}
