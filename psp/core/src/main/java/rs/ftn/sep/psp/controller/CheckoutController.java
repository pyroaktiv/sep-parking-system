package rs.ftn.sep.psp.controller;

import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.psp.dto.CheckoutView;
import rs.ftn.sep.psp.dto.ChooseMethodRequest;
import rs.ftn.sep.psp.dto.RedirectResponse;
import rs.ftn.sep.psp.dto.ReturnView;
import rs.ftn.sep.psp.service.CheckoutService;

/** Javni API checkout stranice; transakciju identifikuje slučajan UUID iz linka (3.3). */
@RestController
@RequestMapping("/api/checkout")
@RequiredArgsConstructor
public class CheckoutController {

    private final CheckoutService checkout;

    @GetMapping("/{id}")
    public CheckoutView view(@PathVariable UUID id) {
        return checkout.view(id);
    }

    @PostMapping("/{id}/method")
    public RedirectResponse choose(@PathVariable UUID id, @Valid @RequestBody ChooseMethodRequest request) {
        return checkout.choose(id, request.code());
    }

    @PostMapping("/{id}/cancel")
    public RedirectResponse cancel(@PathVariable UUID id) {
        return checkout.cancel(id);
    }

    /** Povratna stranica banke: …/checkout/povratak?paymentId=… */
    @GetMapping("/return")
    public ReturnView returnFromBank(@RequestParam String paymentId) {
        return checkout.returnView(paymentId);
    }

    @GetMapping("/methods/{code}/logo")
    public ResponseEntity<byte[]> logo(@PathVariable String code) {
        return checkout.logo(code);
    }
}
