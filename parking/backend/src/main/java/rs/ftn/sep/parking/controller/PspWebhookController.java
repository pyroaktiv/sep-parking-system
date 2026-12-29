package rs.ftn.sep.parking.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.parking.dto.PspPaymentStatus;
import rs.ftn.sep.parking.service.PaymentService;

@RestController
@RequestMapping("/api/psp")
@RequiredArgsConstructor
public class PspWebhookController {

    private final PaymentService paymentService;

    @PostMapping("/webhook")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void paymentStatus(@AuthenticationPrincipal String clientId, @RequestBody PspPaymentStatus status) {
        paymentService.handlePaymentStatus(status, "API_CLIENT", clientId);
    }
}
