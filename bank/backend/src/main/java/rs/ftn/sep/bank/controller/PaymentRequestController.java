package rs.ftn.sep.bank.controller;

import jakarta.validation.Valid;
import java.security.Principal;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.bank.dto.CreatePaymentRequest;
import rs.ftn.sep.bank.dto.PaymentRequestCreated;
import rs.ftn.sep.bank.dto.PaymentStatusResponse;
import rs.ftn.sep.bank.dto.RefundResult;
import rs.ftn.sep.bank.service.PaymentRequestService;
import rs.ftn.sep.bank.service.RefundService;

@RestController
@RequestMapping("/api/v1/payment-requests")
@RequiredArgsConstructor
public class PaymentRequestController {

    private final PaymentRequestService paymentRequestService;
    private final RefundService refundService;

    @PostMapping
    public PaymentRequestCreated create(Principal partner, @Valid @RequestBody CreatePaymentRequest request) {
        return paymentRequestService.create(partner.getName(), request);
    }

    @GetMapping("/{paymentId}")
    public PaymentStatusResponse status(Principal partner, @PathVariable UUID paymentId) {
        return paymentRequestService.statusById(partner.getName(), paymentId);
    }

    @PostMapping("/{paymentId}/refund")
    public RefundResult refund(Principal partner, @PathVariable UUID paymentId) {
        return refundService.refund(partner.getName(), paymentId);
    }

    @GetMapping
    public PaymentStatusResponse statusByStan(Principal partner, @RequestParam String merchantId,
            @RequestParam String stan, @RequestParam Instant pspTimestamp) {
        return paymentRequestService.statusByStan(partner.getName(), merchantId, stan, pspTimestamp);
    }
}
