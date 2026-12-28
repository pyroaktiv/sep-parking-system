package rs.ftn.sep.paypalplugin.controller;

import java.net.URI;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;
import rs.ftn.sep.paypalplugin.config.PluginProperties;
import rs.ftn.sep.paypalplugin.exception.PluginException;
import rs.ftn.sep.paypalplugin.service.PaypalPaymentService;

/**
 * Adrese na koje PayPal vraća kupca, sa ID-jem porudžbine u parametru token. Povratku se ne veruje, nego se
 * stanje čita od PayPal-a. Kupac uvek ide na stranicu PSP-a: ako provera ne uspe, ishod nalazi rekoncilijacija.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class ReturnController {

    private final PluginProperties props;
    private final PaypalPaymentService payments;

    @GetMapping("/return")
    public ResponseEntity<Void> returned(@RequestParam("token") String orderId) {
        return handle(orderId, payments::customerReturned);
    }

    @GetMapping("/cancel")
    public ResponseEntity<Void> cancelled(@RequestParam("token") String orderId) {
        return handle(orderId, payments::customerCancelled);
    }

    private ResponseEntity<Void> handle(String orderId, Consumer<String> action) {
        try {
            action.accept(orderId);
        } catch (PluginException e) {
            log.warn("Povratak sa PayPal-a nije obrađen: {}", e.getCode());
        }
        URI target = UriComponentsBuilder.fromUriString(props.returnUrl())
                .queryParam("paymentId", "{id}")
                .build(orderId);
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(target).build();
    }
}
