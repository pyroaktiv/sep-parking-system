package rs.ftn.sep.psp.controller;

import java.security.Principal;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.plugin.api.PluginResult;
import rs.ftn.sep.plugin.api.PluginTransaction;
import rs.ftn.sep.psp.exception.ApiException;
import rs.ftn.sep.psp.repository.PaymentTransactionRepository;
import rs.ftn.sep.psp.service.PaymentService;

/** Endpointi psp-core-a za plug-inove (ugovor-plugina.md); plug-in identifikuje HMAC potpis. */
@RestController
@RequestMapping("/internal")
@RequiredArgsConstructor
public class InternalController {

    private final PaymentService payments;
    private final PaymentTransactionRepository transactions;

    /** Odgovor je 200 sa trenutnim statusom i kada prelaz nije izvršen: za plug-in to znači „primljeno”. */
    @PostMapping("/results")
    public Map<String, String> report(Principal plugin, @RequestBody PluginResult result) {
        return Map.of("status", payments.report(plugin.getName(), result).getStatus().name());
    }

    /** Za plug-in sa sopstvenom stranicom za plaćanje (npr. kripto, KO). */
    @GetMapping("/transactions/{externalId}")
    public PluginTransaction transaction(Principal plugin, @PathVariable String externalId) {
        return transactions.findByPaymentMethodCodeAndExternalId(plugin.getName(), externalId)
                .map(payments::toPlugin)
                .orElseThrow(() -> ApiException.notFound("Transakcija"));
    }
}
