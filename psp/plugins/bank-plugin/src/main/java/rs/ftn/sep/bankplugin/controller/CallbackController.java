package rs.ftn.sep.bankplugin.controller;

import java.security.Principal;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.bankplugin.client.CoreClient;
import rs.ftn.sep.bankplugin.config.PluginProperties;
import rs.ftn.sep.bankplugin.dto.BankStatus;
import rs.ftn.sep.bankplugin.exception.PluginException;
import rs.ftn.sep.bankplugin.service.BankPaymentService;
import rs.ftn.sep.plugin.api.PluginResult;

@RestController
public class CallbackController {

    private static final Logger log = LoggerFactory.getLogger(CallbackController.class);

    private final PluginProperties props;
    private final BankPaymentService payments;
    private final CoreClient core;

    public CallbackController(PluginProperties props, BankPaymentService payments, CoreClient core) {
        this.props = props;
        this.payments = payments;
        this.core = core;
    }

    @PostMapping("/callback")
    public ResponseEntity<Void> callback(@RequestBody BankStatus status, Principal principal) {
        if (principal == null || !props.bankPartnerCode().equals(principal.getName())) {
            throw new PluginException(HttpStatus.NOT_FOUND, "NOT_FOUND");
        }
        if (props.keyForMethod(status.method()) == null) {
            throw new PluginException(HttpStatus.BAD_REQUEST, "UNKNOWN_METHOD");
        }

        log.info("Callback banke primljen: payment={} method={} status={}", status.paymentId(), status.method(),
                status.status());
        Optional<PluginResult> result = payments.fromCallback(status);
        if (result.isPresent()) {
            boolean found = core.report(status.method(), result.get());
            log.info("Rezultat prosleđen psp-core-u: payment={} core={}", status.paymentId(),
                    found ? "primio" : "transakcija nije pronađena");
        }
        return ResponseEntity.ok().build();
    }
}
