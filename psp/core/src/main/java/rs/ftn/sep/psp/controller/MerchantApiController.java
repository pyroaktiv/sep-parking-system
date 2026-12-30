package rs.ftn.sep.psp.controller;

import jakarta.validation.Valid;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.psp.dto.InitPaymentRequest;
import rs.ftn.sep.psp.dto.InitPaymentResponse;
import rs.ftn.sep.psp.dto.PaymentStatusMessage;
import rs.ftn.sep.psp.service.PaymentService;

/** API za prodavce (parking i ostali klijenti); prodavca identifikuje HMAC potpis (X-Client-Id). */
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class MerchantApiController {

    private final PaymentService payments;

    /** Korak 1: inicijalizacija transakcije; ponovljen zahtev vraća postojeću transakciju (O5). */
    @PostMapping
    public ResponseEntity<InitPaymentResponse> init(Principal merchant, @Valid @RequestBody InitPaymentRequest request) {
        PaymentService.InitResult result;
        try {
            result = payments.init(merchant.getName(), request);
        } catch (DataIntegrityViolationException e) {
            // Isti nalog je istovremeno stigao dvaput; drugi zahtev dobija transakciju koju je upisao prvi.
            result = payments.init(merchant.getName(), request);
        }
        var body = new InitPaymentResponse(result.transaction().getId(), payments.checkoutUrl(result.transaction()));
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(body);
    }

    /** Provera statusa za rekoncilijaciju prodavca (5.2, tačka 6); isti sadržaj kao webhook. */
    @GetMapping("/{merchantOrderId}")
    public PaymentStatusMessage status(Principal merchant, @PathVariable String merchantOrderId) {
        return PaymentStatusMessage.from(payments.findForMerchant(merchant.getName(), merchantOrderId));
    }

    @PostMapping("/{merchantOrderId}/refund")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void refund(Principal merchant, @PathVariable String merchantOrderId) {
        payments.requestRefund(merchant.getName(), merchantOrderId);
    }

    /** Provera statusa po GLOBAL_TRANSACTION_ID (stavka 6b). */
    @GetMapping(params = "globalTransactionId")
    public PaymentStatusMessage statusByGlobalId(Principal merchant, @RequestParam String globalTransactionId) {
        return PaymentStatusMessage.from(payments.findForMerchantByGlobalId(merchant.getName(), globalTransactionId));
    }
}
