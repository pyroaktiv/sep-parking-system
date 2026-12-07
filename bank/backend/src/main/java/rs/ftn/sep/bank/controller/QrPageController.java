package rs.ftn.sep.bank.controller;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.bank.dto.QrPageResponse;
import rs.ftn.sep.bank.service.QrPaymentService;

@RestController
@RequiredArgsConstructor
public class QrPageController {

    private final QrPaymentService qrPayments;

    @GetMapping("/api/pay/{paymentId}/qr")
    public QrPageResponse qr(@PathVariable UUID paymentId) {
        return qrPayments.page(paymentId);
    }
}
