package rs.ftn.sep.parking.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.parking.dto.CreateOrderRequest;
import rs.ftn.sep.parking.dto.CreateOrderResponse;
import rs.ftn.sep.parking.dto.OrderResponse;
import rs.ftn.sep.parking.model.ParkingOrder;
import rs.ftn.sep.parking.service.OrderService;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreateOrderResponse create(@AuthenticationPrincipal UUID userId, @Valid @RequestBody CreateOrderRequest request) {
        ParkingOrder order = orderService.create(userId, request);
        return new CreateOrderResponse(order.getId(), order.getCheckoutUrl());
    }

    @GetMapping
    public List<OrderResponse> findAll(@AuthenticationPrincipal UUID userId) {
        return orderService.findAll(userId).stream().map(OrderResponse::from).toList();
    }

    @GetMapping("/pending")
    public List<OrderResponse> findPending(@AuthenticationPrincipal UUID userId) {
        return orderService.findPending(userId).stream().map(OrderResponse::from).toList();
    }

    @GetMapping("/{id}")
    public OrderResponse get(@AuthenticationPrincipal UUID userId, @PathVariable UUID id) {
        return OrderResponse.from(orderService.get(userId, id));
    }
}
