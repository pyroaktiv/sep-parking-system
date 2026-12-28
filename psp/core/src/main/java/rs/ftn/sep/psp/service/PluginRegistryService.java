package rs.ftn.sep.psp.service;

import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.ftn.sep.plugin.api.PluginDescriptor;
import rs.ftn.sep.psp.client.PluginCallException;
import rs.ftn.sep.psp.client.PluginClient;
import rs.ftn.sep.psp.dto.PortalDtos.PaymentMethodRequest;
import rs.ftn.sep.psp.dto.PortalDtos.PaymentMethodResponse;
import rs.ftn.sep.psp.exception.ApiException;
import rs.ftn.sep.psp.model.PaymentMethod;
import rs.ftn.sep.psp.repository.PaymentMethodRepository;
import rs.ftn.sep.security.crypto.SecretCipher;

/**
 * Registar plug-inova (O9): novi način plaćanja se dodaje tako što se podigne servis, a administrator
 * u portalu unese njegovu adresu, šifru i ključ. Core pročita deskriptor, bez restarta PSP-a.
 */
@Service
@RequiredArgsConstructor
public class PluginRegistryService {

    private final PaymentMethodRepository methods;
    private final PluginClient pluginClient;
    private final SecretCipher cipher;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<PaymentMethodResponse> list() {
        return methods.findAllByOrderByCode().stream().map(PaymentMethodResponse::from).toList();
    }

    /** Registracija ili ponovna registracija (nova adresa ili ključ) plug-ina. */
    @Transactional
    public PaymentMethodResponse register(PaymentMethodRequest request, String adminId) {
        byte[] key;
        try {
            key = SecretCipher.fromBase64(request.pluginKey());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("INVALID_KEY", "Ključ plug-ina mora biti u base64 formatu.");
        }
        if (key.length < 32) {
            throw ApiException.badRequest("INVALID_KEY", "Ključ plug-ina mora imati najmanje 256 bita.");
        }
        String baseUrl = request.baseUrl().replaceAll("/+$", "");

        PluginDescriptor descriptor;
        try {
            descriptor = pluginClient.descriptor(baseUrl, request.code(), key);
        } catch (PluginCallException e) {
            throw ApiException.badRequest("PLUGIN_UNREACHABLE", "Deskriptor plug-ina nije dostupan (proverite adresu, šifru i ključ).");
        }
        if (descriptor == null || !request.code().equals(descriptor.code()) || descriptor.name() == null) {
            throw ApiException.badRequest("DESCRIPTOR_MISMATCH", "Deskriptor plug-ina ne odgovara unetoj šifri.");
        }

        PaymentMethod method = methods.findByCode(request.code()).orElseGet(PaymentMethod::new);
        method.setCode(descriptor.code());
        method.setName(descriptor.name());
        method.setBaseUrl(baseUrl);
        method.setLogoUrl(descriptor.logoUrl());
        method.setLogo(null);
        method.setLogoContentType(null);
        method.setSettingsSchema(descriptor.settings() == null ? List.of() : descriptor.settings());
        method.setPluginSecretEnc(cipher.encrypt(key));
        method.setActive(true);
        methods.save(method);
        audit.log("USER", adminId, "PLUGIN_REGISTERED", "PAYMENT_METHOD", method.getCode(), "SUCCESS",
                Map.of("baseUrl", baseUrl));
        return PaymentMethodResponse.from(method);
    }

    /** Neaktivan plug-in se ne prikazuje na checkout-u, ali plaćanja u toku se završavaju. */
    @Transactional
    public PaymentMethodResponse setActive(String code, boolean active, String adminId) {
        PaymentMethod method = methods.findByCode(code).orElseThrow(() -> ApiException.notFound("Način plaćanja"));
        method.setActive(active);
        audit.log("USER", adminId, active ? "PLUGIN_ENABLED" : "PLUGIN_DISABLED", "PAYMENT_METHOD", code, "SUCCESS", null);
        return PaymentMethodResponse.from(method);
    }
}
