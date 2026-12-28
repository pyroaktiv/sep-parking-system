package rs.ftn.sep.psp.controller;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.ftn.sep.psp.dto.PortalDtos.AccountResponse;
import rs.ftn.sep.psp.dto.PortalDtos.ActiveRequest;
import rs.ftn.sep.psp.dto.PortalDtos.ApiKeyResponse;
import rs.ftn.sep.psp.dto.PortalDtos.ClientResponse;
import rs.ftn.sep.psp.dto.PortalDtos.CreateClientRequest;
import rs.ftn.sep.psp.dto.PortalDtos.CreateUserRequest;
import rs.ftn.sep.psp.dto.PortalDtos.CreatedUserResponse;
import rs.ftn.sep.psp.dto.PortalDtos.MerchantRequest;
import rs.ftn.sep.psp.dto.PortalDtos.MerchantResponse;
import rs.ftn.sep.psp.dto.PortalDtos.MerchantUrlsRequest;
import rs.ftn.sep.psp.dto.PortalDtos.PaymentMethodRequest;
import rs.ftn.sep.psp.dto.PortalDtos.PaymentMethodResponse;
import rs.ftn.sep.psp.dto.PortalDtos.SubscriptionSettingsRequest;
import rs.ftn.sep.psp.dto.PortalDtos.TransactionResponse;
import rs.ftn.sep.psp.service.AuthService;
import rs.ftn.sep.psp.service.PluginRegistryService;
import rs.ftn.sep.psp.service.PortalService;

/** Administratorski portal PSP-a (3.6): klijenti, prodavci, pretplate, registar plug-inova, transakcije. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final PortalService portal;
    private final PluginRegistryService registry;
    private final AuthService authService;

    // ------------------------------------------------------------------ klijenti

    @GetMapping("/clients")
    public List<ClientResponse> clients() {
        return portal.clients();
    }

    @GetMapping("/clients/{clientId}")
    public ClientResponse client(@PathVariable UUID clientId) {
        return portal.client(clientId);
    }

    /** Registracija novog klijenta i njegovog prvog korisnika sa privremenom lozinkom. */
    @PostMapping("/clients")
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedUserResponse createClient(@AuthenticationPrincipal UUID adminId, @Valid @RequestBody CreateClientRequest request) {
        return portal.createClient(request, adminId.toString());
    }

    @PostMapping("/clients/{clientId}/users")
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedUserResponse addUser(@AuthenticationPrincipal UUID adminId, @PathVariable UUID clientId,
            @Valid @RequestBody CreateUserRequest request) {
        return portal.addUser(clientId, request, adminId.toString());
    }

    // ------------------------------------------------------------------ nalozi

    @GetMapping("/users")
    public List<AccountResponse> users() {
        return authService.accounts();
    }

    @PutMapping("/users/{userId}/active")
    public AccountResponse setUserActive(@AuthenticationPrincipal UUID adminId, @PathVariable UUID userId,
            @RequestBody ActiveRequest request) {
        return authService.setActive(userId, request.active(), adminId);
    }

    // ------------------------------------------------------------------ prodavci i pretplate

    @PostMapping("/clients/{clientId}/merchants")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiKeyResponse createMerchant(@AuthenticationPrincipal UUID adminId, @PathVariable UUID clientId,
            @Valid @RequestBody MerchantRequest request) {
        return portal.createMerchant(clientId, request, adminId.toString());
    }

    @PutMapping("/merchants/{merchantId}/urls")
    public MerchantResponse updateUrls(@AuthenticationPrincipal UUID adminId, @PathVariable UUID merchantId,
            @Valid @RequestBody MerchantUrlsRequest request) {
        return portal.updateUrls(merchantId, null, request, adminId.toString());
    }

    @PostMapping("/merchants/{merchantId}/api-key")
    public ApiKeyResponse rotateKey(@AuthenticationPrincipal UUID adminId, @PathVariable UUID merchantId) {
        return portal.rotateKey(merchantId, null, adminId.toString());
    }

    @PutMapping("/merchants/{merchantId}/subscriptions/{code}")
    public MerchantResponse setSubscription(@AuthenticationPrincipal UUID adminId, @PathVariable UUID merchantId,
            @PathVariable String code, @Valid @RequestBody SubscriptionSettingsRequest request) {
        return portal.setSubscriptionSettings(merchantId, code, request.settings(), adminId.toString());
    }

    @PutMapping("/merchants/{merchantId}/subscriptions/{code}/active")
    public MerchantResponse setSubscriptionActive(@AuthenticationPrincipal UUID adminId, @PathVariable UUID merchantId,
            @PathVariable String code, @RequestBody ActiveRequest request) {
        return portal.setSubscriptionActive(merchantId, null, code, request.active(), adminId.toString());
    }

    // ------------------------------------------------------------------ registar plug-inova

    @GetMapping("/payment-methods")
    public List<PaymentMethodResponse> paymentMethods() {
        return registry.list();
    }

    @PostMapping("/payment-methods")
    public PaymentMethodResponse registerPaymentMethod(@AuthenticationPrincipal UUID adminId,
            @Valid @RequestBody PaymentMethodRequest request) {
        return registry.register(request, adminId.toString());
    }

    @PutMapping("/payment-methods/{code}/active")
    public PaymentMethodResponse setPaymentMethodActive(@AuthenticationPrincipal UUID adminId, @PathVariable String code,
            @RequestBody ActiveRequest request) {
        return registry.setActive(code, request.active(), adminId.toString());
    }

    // ------------------------------------------------------------------ transakcije

    @GetMapping("/transactions")
    public List<TransactionResponse> transactions(@RequestParam(required = false) UUID merchantId) {
        return portal.transactions(null, merchantId);
    }
}
