package rs.ftn.sep.paypalplugin.controller;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.paypalplugin.config.PluginProperties;
import rs.ftn.sep.paypalplugin.dto.RefundResponse;
import rs.ftn.sep.paypalplugin.service.PaypalPaymentService;
import rs.ftn.sep.plugin.api.PluginDescriptor;
import rs.ftn.sep.plugin.api.PluginResult;
import rs.ftn.sep.plugin.api.PluginTransaction;
import rs.ftn.sep.plugin.api.StartPaymentResponse;

/** Ugovor plug-ina prema psp-core-u; svaki zahtev je potpisan HMAC-om. */
@RestController
@RequestMapping("/paypal")
@RequiredArgsConstructor
public class PaypalController {

    private final PluginProperties props;
    private final PaypalPaymentService payments;

    @GetMapping("/descriptor")
    public PluginDescriptor descriptor() {
        return new PluginDescriptor(
                PluginProperties.PAYPAL,
                "PayPal",
                props.publicUrl() + "/logo.svg",
                List.of(new PluginDescriptor.Setting(PaypalPaymentService.MERCHANT_SETTING, "PayPal ID trgovca", true)));
    }

    @PostMapping("/payments")
    public StartPaymentResponse start(@RequestBody PluginTransaction tx) {
        return payments.start(tx);
    }

    @PostMapping("/payments/status")
    public List<PluginResult> status(@RequestBody PluginTransaction tx) {
        return List.of(payments.status(tx));
    }

    @PostMapping("/payments/refund")
    public RefundResponse refund(@RequestBody PluginTransaction tx) {
        return payments.refund(tx);
    }
}
