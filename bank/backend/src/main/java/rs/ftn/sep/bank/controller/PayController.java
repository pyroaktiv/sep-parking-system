package rs.ftn.sep.bank.controller;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.bank.dto.CardPaymentForm;
import rs.ftn.sep.bank.dto.PaymentPageResponse;
import rs.ftn.sep.bank.dto.PaymentResult;
import rs.ftn.sep.bank.service.CardPaymentService;

@RestController
@RequestMapping("/api/pay/{paymentId}")
@RequiredArgsConstructor
public class PayController {

    private final CardPaymentService cardPaymentService;

    @GetMapping
    public PaymentPageResponse page(@PathVariable UUID paymentId) {
        return cardPaymentService.page(paymentId);
    }

    @PostMapping
    public PaymentResult pay(@PathVariable UUID paymentId, @RequestBody CardPaymentForm form) {
        return cardPaymentService.pay(paymentId, form);
    }

    @PostMapping("/cancel")
    public PaymentResult cancel(@PathVariable UUID paymentId) {
        return cardPaymentService.cancel(paymentId);
    }
}
