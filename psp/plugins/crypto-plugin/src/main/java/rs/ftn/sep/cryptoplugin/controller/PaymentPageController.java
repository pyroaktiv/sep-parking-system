package rs.ftn.sep.cryptoplugin.controller;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.cryptoplugin.dto.PaymentView;
import rs.ftn.sep.cryptoplugin.service.CryptoPaymentService;

@RestController
@RequestMapping("/api/payments/{id}")
@RequiredArgsConstructor
public class PaymentPageController {

    private final CryptoPaymentService payments;

    @GetMapping
    public PaymentView view(@PathVariable UUID id) {
        return payments.view(id.toString());
    }

    @PostMapping("/check")
    public PaymentView check(@PathVariable UUID id) {
        return payments.check(id.toString());
    }

    @PostMapping("/cancel")
    public PaymentView cancel(@PathVariable UUID id) {
        return payments.cancel(id.toString());
    }
}
