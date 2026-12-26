package rs.ftn.sep.cryptoplugin.controller;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.cryptoplugin.config.PluginProperties;
import rs.ftn.sep.cryptoplugin.service.CryptoPaymentService;
import rs.ftn.sep.plugin.api.PluginDescriptor;
import rs.ftn.sep.plugin.api.PluginResult;
import rs.ftn.sep.plugin.api.PluginTransaction;
import rs.ftn.sep.plugin.api.StartPaymentResponse;

@RestController
@RequestMapping("/crypto")
@RequiredArgsConstructor
public class CryptoController {

    private final PluginProperties props;
    private final CryptoPaymentService payments;

    @GetMapping("/descriptor")
    public PluginDescriptor descriptor() {
        return new PluginDescriptor(
                PluginProperties.CRYPTO,
                "Kriptovaluta (ETH)",
                props.publicUrl() + "/logo.svg",
                List.of(new PluginDescriptor.Setting(CryptoPaymentService.WALLET_SETTING, "Adresa novčanika (Sepolia)", true)));
    }

    @PostMapping("/payments")
    public StartPaymentResponse start(@RequestBody PluginTransaction tx) {
        return payments.start(tx);
    }

    @PostMapping("/payments/status")
    public List<PluginResult> status(@RequestBody PluginTransaction tx) {
        return List.of(payments.status(tx));
    }
}
