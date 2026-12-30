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
import rs.ftn.sep.parking.dto.CreateOrderResponse;
import rs.ftn.sep.parking.dto.ExtendSessionRequest;
import rs.ftn.sep.parking.dto.SessionResponse;
import rs.ftn.sep.parking.model.ParkingOrder;
import rs.ftn.sep.parking.service.ExtensionService;
import rs.ftn.sep.parking.service.SessionService;

@RestController
@RequestMapping("/api/sessions")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;
    private final ExtensionService extensionService;

    @GetMapping("/active")
    public List<SessionResponse> findActive(@AuthenticationPrincipal UUID userId) {
        return sessionService.findActive(userId).stream()
                .map(s -> SessionResponse.from(s, extensionService.findOffer(s).orElse(null)))
                .toList();
    }

    @PostMapping("/{id}/extension")
    @ResponseStatus(HttpStatus.CREATED)
    public CreateOrderResponse extend(@AuthenticationPrincipal UUID userId, @PathVariable UUID id,
                                      @Valid @RequestBody ExtendSessionRequest request) {
        ParkingOrder order = extensionService.create(userId, id, request);
        return new CreateOrderResponse(order.getId(), order.getCheckoutUrl());
    }
}
