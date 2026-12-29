package rs.ftn.sep.bankplugin.controller;

import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.bankplugin.config.PluginProperties;
import rs.ftn.sep.bankplugin.exception.PluginException;
import rs.ftn.sep.bankplugin.service.BankPaymentService;
import rs.ftn.sep.plugin.api.PluginDescriptor;
import rs.ftn.sep.plugin.api.PluginResult;
import rs.ftn.sep.plugin.api.PluginTransaction;
import rs.ftn.sep.plugin.api.RefundResponse;
import rs.ftn.sep.plugin.api.StartPaymentResponse;

@RestController
@RequestMapping("/card")
public class CardController {

    private final PluginProperties props;
    private final BankPaymentService payments;

    public CardController(PluginProperties props, BankPaymentService payments) {
        this.props = props;
        this.payments = payments;
    }

    @GetMapping("/descriptor")
    public PluginDescriptor descriptor(Principal principal) {
        requireCore(principal);
        return new PluginDescriptor(
                PluginProperties.CARD,
                "Platna kartica",
                props.publicUrl() + "/card/logo.svg",
                List.of(new PluginDescriptor.Setting(BankPaymentService.MERCHANT_SETTING, "MERCHANT_ID kod banke", true)));
    }

    @PostMapping("/payments")
    public StartPaymentResponse start(@RequestBody PluginTransaction tx, Principal principal) {
        requireCore(principal);
        return payments.start(PluginProperties.CARD, tx);
    }

    @PostMapping("/payments/status")
    public PluginResult status(@RequestBody PluginTransaction tx, Principal principal) {
        requireCore(principal);
        return payments.status(tx);
    }

    @PostMapping("/payments/refund")
    public RefundResponse refund(@RequestBody PluginTransaction tx, Principal principal) {
        requireCore(principal);
        return payments.refund(tx);
    }

    private static void requireCore(Principal principal) {
        if (principal == null || !PluginProperties.CARD.equals(principal.getName())) {
            throw new PluginException(HttpStatus.NOT_FOUND, "NOT_FOUND");
        }
    }
}
